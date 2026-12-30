package com.deepseek.studyhelper

import android.app.Application

class StudyHelperApp : Application() {
  val container: AppContainer by lazy { AppContainer(this) }
}
