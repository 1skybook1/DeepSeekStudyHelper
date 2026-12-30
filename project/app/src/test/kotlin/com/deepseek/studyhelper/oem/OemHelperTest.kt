package com.deepseek.studyhelper.oem

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OemHelperTest {

  @Test
  fun detectsVivoRealmeXiaomiAndOtherBrands() {
    assertEquals(OemBrand.VIVO, OemHelper.detectBrand("vivo", "vivo"))
    assertEquals(OemBrand.VIVO, OemHelper.detectBrand("vivo", "iQOO"))
    assertEquals(OemBrand.REALME_OPPO, OemHelper.detectBrand("realme", "realme"))
    assertEquals(OemBrand.REALME_OPPO, OemHelper.detectBrand("OPPO", "OPPO"))
    assertEquals(OemBrand.REALME_OPPO, OemHelper.detectBrand("OnePlus", "OnePlus"))
    assertEquals(OemBrand.XIAOMI, OemHelper.detectBrand("Xiaomi", "Redmi"))
    assertEquals(OemBrand.XIAOMI, OemHelper.detectBrand("Xiaomi", "POCO"))
    assertEquals(OemBrand.OTHER, OemHelper.detectBrand("Google", "google"))
  }

  @Test
  fun checklistsAlwaysIncludeRestrictedSettingsGuideAndBrandSpecificSteps() {
    listOf(OemBrand.VIVO, OemBrand.REALME_OPPO, OemBrand.XIAOMI, OemBrand.OTHER).forEach { brand ->
      val checklist = OemHelper.getChecklistFor(brand)
      assertTrue(checklist.steps.any { it.contains("允许受限设置") })
    }

    assertTrue(OemHelper.getChecklistFor(OemBrand.XIAOMI).steps.any { it.contains("后台弹出界面") })
    assertTrue(OemHelper.getChecklistFor(OemBrand.VIVO).steps.any { it.contains("后台高耗电") })
    assertTrue(OemHelper.getChecklistFor(OemBrand.REALME_OPPO).steps.any { it.contains("完全后台行为") || it.contains("自启动") })
  }
}
