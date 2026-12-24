package ru.yandex.practicum.filmorate.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.yandex.practicum.filmorate.exception.ValidationException;
import ru.yandex.practicum.filmorate.model.Film;
import ru.yandex.practicum.filmorate.storage.director.DirectorStorage;
import ru.yandex.practicum.filmorate.storage.event.EventStorage;
import ru.yandex.practicum.filmorate.storage.film.FilmStorage;
import ru.yandex.practicum.filmorate.storage.user.UserStorage;

import java.util.Collection;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FilmServicePopularTest {
    @Mock
    private FilmStorage filmStorage;

    @Mock
    private UserStorage userStorage;

    @Mock
    private DirectorStorage directorStorage;

    @Mock
    private EventStorage eventStorage;

    private FilmService filmService;

    @BeforeEach
    void setUp() {
        filmService = new FilmService(filmStorage, userStorage, directorStorage, eventStorage);
    }

    @Test
    void getPopularThrowsValidationWhenCountNotPositive() {
        assertThatThrownBy(() -> filmService.getPopular(0, null, null))
                .isInstanceOf(ValidationException.class);

        verifyNoInteractions(filmStorage);
    }

    @Test
    void getPopularThrowsValidationWhenGenreIdNotPositive() {
        assertThatThrownBy(() -> filmService.getPopular(10, 0, null))
                .isInstanceOf(ValidationException.class);

        verifyNoInteractions(filmStorage);
    }

    @Test
    void getPopularThrowsValidationWhenYearNotPositive() {
        assertThatThrownBy(() -> filmService.getPopular(10, null, -2000))
                .isInstanceOf(ValidationException.class);

        verifyNoInteractions(filmStorage);
    }

    @Test
    void getPopularPassesFiltersToStorage() {
        Film film = new Film();
        film.setId(1L);
        when(filmStorage.findPopular(5, 2, 2001)).thenReturn(List.of(film));

        Collection<Film> result = filmService.getPopular(5, 2, 2001);

        assertThat(result).containsExactly(film);
        verify(filmStorage).findPopular(5, 2, 2001);
    }

    @Test
    void getPopularWithoutFiltersPassesNulls() {
        filmService.getPopular(10, null, null);

        verify(filmStorage).findPopular(10, null, null);
    }
}
