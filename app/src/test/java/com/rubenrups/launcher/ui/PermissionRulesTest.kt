package com.rubenrups.launcher.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class PermissionRulesTest {
    @Test fun granted_wins() = assertEquals(PermissionState.Granted, PermissionRules.resolve(true, true, false))
    @Test fun neverAsked_isAskable() = assertEquals(PermissionState.Askable, PermissionRules.resolve(false, false, false))
    @Test fun deniedOnce_withRationale_isAskable() = assertEquals(PermissionState.Askable, PermissionRules.resolve(false, true, true))
    @Test fun askedAndNoRationale_isPermanentlyDenied() = assertEquals(PermissionState.PermanentlyDenied, PermissionRules.resolve(false, true, false))
}
