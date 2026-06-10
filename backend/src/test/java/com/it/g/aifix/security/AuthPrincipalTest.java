package com.it.g.aifix.security;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class AuthPrincipalTest {

    @Test
    void reviewerRoleDoesNotGrantManagementAccess() {
        AuthPrincipal principal = new AuthPrincipal(9L, "auditor", List.of("REVIEWER"));

        assertThat(principal.isAdministrator()).isFalse();
        assertThat(principal.hasAnyRole(new String[]{"REVIEWER"})).isFalse();
        assertThat(principal.hasAnyRole(new String[]{"REVIEWER", "ADMINISTRATOR"})).isFalse();
    }
}
