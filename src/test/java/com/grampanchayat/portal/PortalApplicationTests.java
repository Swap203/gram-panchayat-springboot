package com.grampanchayat.portal;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Smoke tests: the app boots, seeds data and the main pages render in both languages. */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:gptest;MODE=MySQL;DATABASE_TO_LOWER=TRUE;CASE_INSENSITIVE_IDENTIFIERS=TRUE",
        "app.upload-dir=target/test-data/uploads", "app.private-dir=target/test-data/private",
        "app.seed-demo=true", "app.village-mr=चाचणी", "app.village-en=Testgaon"})
@AutoConfigureMockMvc
class PortalApplicationTests {

    @Autowired MockMvc mvc;

    @Test
    void publicPagesRender() throws Exception {
        for (String url : new String[]{"/", "/about", "/panchayat", "/gallery", "/events", "/notices", "/schemes", "/development",
                "/documents", "/ads", "/birthdays", "/contact", "/services", "/services/birth", "/track", "/verify", "/search?q=gram"}) {
            mvc.perform(get(url)).andExpect(status().isOk());
        }
    }

    @Test
    void homeIsMarathiByDefaultAndSwitchesToEnglish() throws Exception {
        mvc.perform(get("/")).andExpect(status().isOk()).andExpect(content().string(containsString("ग्रामपंचायत चाचणी")));
        mvc.perform(get("/").param("lang", "en")).andExpect(status().isOk()).andExpect(content().string(containsString("Gram Panchayat Testgaon")));
    }

    @Test
    void adminNeedsLogin() throws Exception {
        mvc.perform(get("/admin")).andExpect(status().is3xxRedirection());
        mvc.perform(get("/admin/login")).andExpect(status().isOk());
    }

    @Test
    @WithMockUser(username = "nobody", roles = "OPERATOR")
    void operatorCannotOpenThemeSettings() throws Exception {
        mvc.perform(get("/admin/theme")).andExpect(status().isForbidden());
    }
}
