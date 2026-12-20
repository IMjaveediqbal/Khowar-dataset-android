package com.example.security

import com.example.data.model.UserRole
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RbacPolicyTest {
    @Test
    fun contributorCanContributeButCannotValidateOrManageUsers() {
        assertTrue(RbacPolicy.can(UserRole.CONTRIBUTOR, RbacPermission.CONTRIBUTE_DATA))
        assertFalse(RbacPolicy.can(UserRole.CONTRIBUTOR, RbacPermission.VALIDATE_COMMUNITY))
        assertFalse(RbacPolicy.can(UserRole.CONTRIBUTOR, RbacPermission.MANAGE_USERS))
    }

    @Test
    fun validatorCanContributeAndValidateButNotExpertVerify() {
        assertTrue(RbacPolicy.can(UserRole.VALIDATOR, RbacPermission.CONTRIBUTE_DATA))
        assertTrue(RbacPolicy.can(UserRole.VALIDATOR, RbacPermission.VALIDATE_COMMUNITY))
        assertFalse(RbacPolicy.can(UserRole.VALIDATOR, RbacPermission.VERIFY_EXPERT))
        assertFalse(RbacPolicy.can(UserRole.VALIDATOR, RbacPermission.RELEASE_DATASET))
    }

    @Test
    fun expertCanVerifyButDoesNotReceiveResearchAccessAutomatically() {
        assertTrue(RbacPolicy.can(UserRole.EXPERT, RbacPermission.CONTRIBUTE_DATA))
        assertTrue(RbacPolicy.can(UserRole.EXPERT, RbacPermission.VERIFY_EXPERT))
        assertFalse(RbacPolicy.can(UserRole.EXPERT, RbacPermission.ACCESS_RESEARCH_HUB))
        assertFalse(RbacPolicy.can(UserRole.EXPERT, RbacPermission.RELEASE_DATASET))
    }

    @Test
    fun researcherCanAccessResearchButCannotModerate() {
        assertTrue(RbacPolicy.can(UserRole.RESEARCHER, RbacPermission.CONTRIBUTE_DATA))
        assertTrue(RbacPolicy.can(UserRole.RESEARCHER, RbacPermission.ACCESS_RESEARCH_HUB))
        assertFalse(RbacPolicy.can(UserRole.RESEARCHER, RbacPermission.MODERATE_COMMUNITY))
    }

    @Test
    fun moderatorCanContributeAndModerateWithoutAdminAccess() {
        assertTrue(RbacPolicy.can(UserRole.MODERATOR, RbacPermission.CONTRIBUTE_DATA))
        assertTrue(RbacPolicy.can(UserRole.MODERATOR, RbacPermission.MODERATE_COMMUNITY))
        assertFalse(RbacPolicy.can(UserRole.MODERATOR, RbacPermission.MANAGE_USERS))
        assertFalse(RbacPolicy.can(UserRole.MODERATOR, RbacPermission.RELEASE_DATASET))
    }

    @Test
    fun dataStewardAndAuditorHaveNarrowResponsibilities() {
        assertTrue(RbacPolicy.can(UserRole.DATA_STEWARD, RbacPermission.MANAGE_METADATA))
        assertFalse(RbacPolicy.can(UserRole.DATA_STEWARD, RbacPermission.VERIFY_EXPERT))
        assertTrue(RbacPolicy.can(UserRole.AUDITOR, RbacPermission.VIEW_AUDIT_LOGS))
        assertFalse(RbacPolicy.can(UserRole.AUDITOR, RbacPermission.MANAGE_DATASET))
    }

    @Test
    fun onlyAdministratorsRelease() {
        assertTrue(RbacPolicy.can(UserRole.ADMIN, RbacPermission.RELEASE_DATASET))
        assertTrue(RbacPolicy.can(UserRole.SUPER_ADMIN, RbacPermission.MANAGE_SECURITY))
        assertFalse(RbacPolicy.can(UserRole.MODERATOR, RbacPermission.RELEASE_DATASET))
    }

    @Test
    fun adminCannotAppointAdminButSuperAdminCan() {
        assertFalse(com.example.data.model.RbacPolicy.canAssignRole(UserRole.ADMIN, UserRole.ADMIN))
        assertTrue(com.example.data.model.RbacPolicy.canAssignRole(UserRole.SUPER_ADMIN, UserRole.ADMIN))
        assertFalse(com.example.data.model.RbacPolicy.canAssignRole(UserRole.SUPER_ADMIN, UserRole.SUPER_ADMIN))
        assertFalse(com.example.data.model.RbacPolicy.canAssignRole(UserRole.ADMIN, UserRole.SUPER_ADMIN))
    }
}
