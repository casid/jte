package gg.jte.springframework.boot.autoconfigure.servlet;

import jakarta.servlet.RequestDispatcher;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {"gg.jte.development-mode=true", "spring.main.web-application-type=servlet"})
@AutoConfigureMockMvc
public class JteSpringBootServletErrorViewTests {

    private static MockHttpServletRequestBuilder errorPage(int status) {
        return get("/error")
                .accept(MediaType.TEXT_HTML)
                .requestAttr(RequestDispatcher.ERROR_STATUS_CODE, status)
                .requestAttr(RequestDispatcher.ERROR_REQUEST_URI, "/missing");
    }

    @Test
    void statusTemplate(@Autowired MockMvc mvc) throws Exception {
        mvc.perform(errorPage(404))
                .andExpect(status().isNotFound())
                .andExpect(content().string(containsString("jte error 404")));
    }

    @Test
    void clientErrorSeriesTemplate(@Autowired MockMvc mvc) throws Exception {
        mvc.perform(errorPage(403))
                .andExpect(status().isForbidden())
                .andExpect(content().string(containsString("jte 4xx")));
    }

    @Test
    void serverErrorSeriesTemplate(@Autowired MockMvc mvc) throws Exception {
        mvc.perform(errorPage(503))
                .andExpect(status().isServiceUnavailable())
                .andExpect(content().string(containsString("jte 5xx")));
    }
}
