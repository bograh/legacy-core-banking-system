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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@RunWith(SpringRunner.class)
@SpringBootTest
@AutoConfigureMockMvc
public class AccountRestControllerTest {

    @Autowired
    private MockMvc mvc;

    @Test
    public void anonymousIsUnauthorized() throws Exception {
        mvc.perform(get("/api/accounts/1002003001")).andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(username = "jdoe", roles = "CUSTOMER")
    public void customerCanSeeOwnAccount() throws Exception {
        mvc.perform(get("/api/accounts/1002003001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accountNumber").value("1002003001"))
                .andExpect(jsonPath("$.ownerName").value("John Doe"));
    }

    @Test
    @WithMockUser(username = "jdoe", roles = "CUSTOMER")
    public void customerCannotSeeOtherAccount() throws Exception {
        mvc.perform(get("/api/accounts/1002003003")).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "jdoe", roles = "CUSTOMER")
    public void customerCannotSeeOtherStatement() throws Exception {
        mvc.perform(get("/api/accounts/1002003003/statement")).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "jdoe", roles = "CUSTOMER")
    public void customerListsOnlyOwnAccounts() throws Exception {
        mvc.perform(get("/api/accounts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    @WithMockUser(username = "teller1", roles = "TELLER")
    public void tellerCanSeeAnyAccount() throws Exception {
        mvc.perform(get("/api/accounts/1002003003")).andExpect(status().isOk());
    }

    @Test
    @WithMockUser(username = "nobody", roles = "CUSTOMER")
    public void unknownAccountIs404() throws Exception {
        mvc.perform(get("/api/accounts/0000000000")).andExpect(status().isNotFound());
    }
}
