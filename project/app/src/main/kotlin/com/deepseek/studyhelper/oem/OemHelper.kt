package com.deepseek.studyhelper.oem

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings

enum class OemBrand(val displayName: String) {
  VIVO("vivo / iQOO（OriginOS）"),
  REALME_OPPO("realme / OPPO（realme UI / ColorOS）"),
  XIAOMI("小米 / 红米（HyperOS / MIUI）"),
  OTHER("通用安卓设备"),
}

data class OemChecklist(
  val title: String,
  val steps: List<String>,
)

data class OemShortcutAction(
  val label: String,
  val candidateIntents: List<Intent>,
)

object OemHelper {

  fun detectBrand(
    manufacturer: String = Build.MANUFACTURER.orEmpty(),
    brand: String = Build.BRAND.orEmpty(),
  ): OemBrand {
    val combined = "${manufacturer.lowercase()} ${brand.lowercase()}"
    return when {
      "vivo" in combined || "iqoo" in combined -> OemBrand.VIVO
      "realme" in combined || "oppo" in combined || "oneplus" in combined -> OemBrand.REALME_OPPO
      "xiaomi" in combined || "redmi" in combined || "poco" in combined -> OemBrand.XIAOMI
      else -> OemBrand.OTHER
    }
  }

  fun getChecklistFor(brand: OemBrand): OemChecklist {
    val restrictedStep =
      "Android 13+ 侧载解锁：点下方「应用信息」→ 右上角 ⋮ → 点击「允许受限设置」，再前往无障碍开启「手机搜题助手」。"
    return when (brand) {
      OemBrand.XIAOMI -> OemChecklist(
        title = "小米 / 红米（HyperOS / MIUI）必开项",
        steps = listOf(
          restrictedStep,
          "权限管理：开启「显示悬浮窗」与「后台弹出界面」（用于后台异常时拉起方案 A 相机兜底）。",
          "省电策略：设置为「无限制」，并开启「自启动」或在最近任务中锁定本应用。",
        ),
      )
      OemBrand.VIVO -> OemChecklist(
        title = "vivo / iQOO（OriginOS）必开项",
        steps = listOf(
          restrictedStep,
          "权限管理（i管家）：开启「悬浮窗」与「后台弹出界面」。",
          "耗电管理：允许「后台高耗电」，避免切到其他应用几分钟后无障碍与悬浮窗被回收。",
        ),
      )
      OemBrand.REALME_OPPO -> OemChecklist(
        title = "realme / OPPO（realme UI / ColorOS）必开项",
        steps = listOf(
          restrictedStep,
          "应用权限：开启「悬浮窗」与「允许应用自启动」。",
          "耗电管理：选择「允许完全后台行为」；若系统限制后台打开相机，将自动使用方案 A 半透明弹窗兜底。",
        ),
      )
      OemBrand.OTHER -> OemChecklist(
        title = "权限与保活设置指引",
        steps = listOf(
          restrictedStep,
          "确保已开启「显示在其他应用上层（悬浮窗）」、「相机」与「通知」权限。",
          "在电池设置中将本应用设为「不受限制」，防止悬浮窗被后台清理。",
        ),
      )
    }
  }

  fun createSettingsIntents(context: Context, brand: OemBrand): List<OemShortcutAction> {
    val pkg = context.packageName
    val appDetails = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
      data = Uri.fromParts("package", pkg, null)
    }
    val accessibility = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
    val battery = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
      data = Uri.fromParts("package", pkg, null)
    }
    val batteryFallback = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)

    val oemPermissionIntents = when (brand) {
      OemBrand.XIAOMI -> listOf(
        Intent("miui.intent.action.APP_PERM_EDITOR").apply {
          setClassName("com.miui.securitycenter", "com.miui.permcenter.permissions.PermissionsEditorActivity")
          putExtra("extra_pkgname", pkg)
        },
        appDetails,
      )
      OemBrand.VIVO -> listOf(
        Intent().apply {
          component = ComponentName(
            "com.vivo.permissionmanager",
            "com.vivo.permissionmanager.activity.SoftPermissionDetailActivity",
          )
          putExtra("packagename", pkg)
        },
        appDetails,
      )
      OemBrand.REALME_OPPO -> listOf(
        Intent().apply {
          component = ComponentName(
            "com.coloros.safecenter",
            "com.coloros.safecenter.permission.PermissionAppAllPermissionActivity",
          )
          putExtra("packageName", pkg)
        },
        appDetails,
      )
      OemBrand.OTHER -> listOf(appDetails)
    }

    return listOf(
      OemShortcutAction("应用信息（允许受限设置）", listOf(appDetails)),
      OemShortcutAction("品牌权限页（悬浮窗/后台弹窗）", oemPermissionIntents),
      OemShortcutAction("无障碍截屏设置", listOf(accessibility)),
      OemShortcutAction("电池无限制白名单", listOf(battery, batteryFallback, appDetails)),
    )
  }

  fun launchFirstAvailable(context: Context, intents: List<Intent>): Boolean {
    for (intent in intents) {
      val resolved = intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      val started = runCatching {
        context.startActivity(resolved)
        true
      }.getOrDefault(false)
      if (started) return true
    }
    return false
  }
}
