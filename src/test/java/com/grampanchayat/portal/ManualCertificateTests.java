package com.grampanchayat.portal;

import com.grampanchayat.portal.model.Certificate;
import com.grampanchayat.portal.repo.CertificateRepo;
import com.grampanchayat.portal.repo.UserRepo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Manual certificate: officer fills the form at the office and issues in Marathi + English. */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:gpmanual;MODE=MySQL;DATABASE_TO_LOWER=TRUE;CASE_INSENSITIVE_IDENTIFIERS=TRUE",
        "app.upload-dir=target/test-data/uploads", "app.private-dir=target/test-data/private", "app.seed-demo=false"})
@AutoConfigureMockMvc
class ManualCertificateTests {

    @Autowired MockMvc mvc;
    @Autowired UserRepo users;
    @Autowired CertificateRepo certs;

    @BeforeEach
    void adminReady() {
        users.findByUsername("admin").ifPresent(u -> { u.mustChangePassword = false; users.save(u); });
    }

    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    void issueBilingualCertificate() throws Exception {
        mvc.perform(get("/admin/manual-certificate")).andExpect(status().isOk());
        mvc.perform(get("/admin/manual-certificate/residence")).andExpect(status().isOk());

        var form = post("/admin/manual-certificate/residence").with(csrf())
                .param("cert_lang", "both")
                .param("v[full_name][mr]", "गीता जाधव").param("v[full_name][en]", "Geeta Jadhav")
                .param("v[address][mr]", "प्रभाग ३").param("v[address][en]", "Ward 3")
                .param("v[years][mr]", "१५").param("v[years][en]", "15");

        mvc.perform(form.param("action", "preview")).andExpect(status().isOk())
                .andExpect(content().string(containsString("गीता जाधव")))
                .andExpect(content().string(containsString("Geeta Jadhav")));

        mvc.perform(post("/admin/manual-certificate/residence").with(csrf())
                        .param("cert_lang", "both")
                        .param("v[full_name][mr]", "गीता जाधव").param("v[full_name][en]", "Geeta Jadhav")
                        .param("v[address][mr]", "प्रभाग ३").param("v[address][en]", "Ward 3")
                        .param("v[years][mr]", "१५").param("v[years][en]", "15")
                        .param("action", "issue"))
                .andExpect(status().is3xxRedirection());

        Certificate c = certs.findAll().get(0);
        assertThat(c.languages).isEqualTo("both");
        assertThat(c.bodyMr).contains("गीता जाधव");
        assertThat(c.bodyEn).contains("Geeta Jadhav");

        mvc.perform(get("/admin/certificates/" + c.id).param("l", "both")).andExpect(status().isOk())
                .andExpect(content().string(containsString("Geeta Jadhav")))
                .andExpect(content().string(containsString("गीता जाधव")));
        mvc.perform(get("/verify").param("code", c.verifyCode)).andExpect(status().isOk());
    }

    @Test
    @WithMockUser(username = "clerk", roles = "OPERATOR")
    void operatorCannotIssue() throws Exception {
        mvc.perform(get("/admin/manual-certificate")).andExpect(status().isForbidden());
    }
}
