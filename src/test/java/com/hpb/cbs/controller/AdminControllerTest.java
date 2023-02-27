package com.hpb.cbs.controller;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.junit4.SpringRunner;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@RunWith(SpringRunner.class)
@SpringBootTest
@AutoConfigureMockMvc
public class AdminControllerTest {

    @Autowired
    private MockMvc mvc;

    @Test
    public void auditRequiresLogin() throws Exception {
        mvc.perform(get("/api/admin/audit")).andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(username = "jdoe", roles = "CUSTOMER")
    public void customerCannotReadAudit() throws Exception {
        mvc.perform(get("/api/admin/audit")).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "teller1", roles = "TELLER")
    public void tellerCannotReadAudit() throws Exception {
        mvc.perform(get("/api/admin/audit")).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "admin", roles = {"ADMIN", "TELLER"})
    public void adminCanReadAudit() throws Exception {
        mvc.perform(get("/api/admin/audit")).andExpect(status().isOk());
    }

    @Test
    @WithMockUser(username = "admin", roles = {"ADMIN", "TELLER"})
    public void adminCanListInterestRuns() throws Exception {
        mvc.perform(get("/api/admin/interest/runs")).andExpect(status().isOk());
    }
}
