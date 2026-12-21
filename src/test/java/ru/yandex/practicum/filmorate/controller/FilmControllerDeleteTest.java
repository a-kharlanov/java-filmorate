package ru.yandex.practicum.filmorate.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import ru.yandex.practicum.filmorate.exception.NotFoundException;
import ru.yandex.practicum.filmorate.service.FilmService;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(FilmController.class)
class FilmControllerDeleteTest {
    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private FilmService filmService;

    @Test
    void deleteFilmReturnsOk() throws Exception {
        mockMvc.perform(delete("/films/{filmId}", 1L))
                .andExpect(status().isOk());

        verify(filmService).delete(1L);
    }

    @Test
    void deleteUnknownFilmReturnsNotFound() throws Exception {
        doThrow(new NotFoundException("Фильм с id = 999 не найден"))
                .when(filmService).delete(999L);

        mockMvc.perform(delete("/films/{filmId}", 999L))
                .andExpect(status().isNotFound());
    }
}
