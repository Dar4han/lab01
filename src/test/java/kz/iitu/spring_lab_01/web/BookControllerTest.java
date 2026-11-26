package kz.iitu.spring_lab_01.web;

import kz.iitu.spring_lab_01.catalog.Book;
import kz.iitu.spring_lab_01.catalog.BookNotFoundException;
import kz.iitu.spring_lab_01.catalog.BookService;
import kz.iitu.spring_lab_01.security.SecurityConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.BDDMockito.given;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(BookRestController.class)
@Import(SecurityConfiguration.class)
@WithMockUser(username = "admin", roles = "ADMIN")
class BookControllerTest {

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    BookService service;

    @Test
    void existingBookIsReturnedWithItsTitle() throws Exception {
        given(service.requireById(1L)).willReturn(new Book(1L, "Dune", "Herbert", 1965));

        mockMvc.perform(get("/api/books/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Dune"));
    }

    @Test
    void missingBookBecomes404() throws Exception {
        given(service.requireById(7L)).willThrow(new BookNotFoundException(7L));

        mockMvc.perform(get("/api/books/7"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("No book with id 7"));
    }

    @Test
    void blankTitleIsRejectedBeforeTheBookIsStored() throws Exception {
        mockMvc.perform(post("/api/books")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"\",\"author\":\"Herbert\",\"year\":1965}"))
                .andExpect(status().isBadRequest());
    }
}
