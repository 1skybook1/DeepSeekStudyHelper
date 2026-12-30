package com.deepseek.studyhelper.camera

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry

class ServiceLifecycleOwner : LifecycleOwner {
  private val registry = LifecycleRegistry(this)

  override val lifecycle: Lifecycle
    get() = registry

  fun start() {
    registry.currentState = Lifecycle.State.STARTED
  }

  fun resume() {
    registry.currentState = Lifecycle.State.RESUMED
  }

  fun pause() {
    if (registry.currentState.isAtLeast(Lifecycle.State.STARTED)) {
      registry.currentState = Lifecycle.State.STARTED
    }
  }

  fun stop() {
    if (registry.currentState != Lifecycle.State.DESTROYED) {
      registry.currentState = Lifecycle.State.CREATED
    }
  }

  fun destroy() {
    registry.currentState = Lifecycle.State.DESTROYED
  }
}
