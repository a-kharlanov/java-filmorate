package ru.yandex.practicum.filmorate.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.yandex.practicum.filmorate.exception.NotFoundException;
import ru.yandex.practicum.filmorate.model.Film;
import ru.yandex.practicum.filmorate.model.User;
import ru.yandex.practicum.filmorate.storage.director.DirectorStorage;
import ru.yandex.practicum.filmorate.storage.event.EventStorage;
import ru.yandex.practicum.filmorate.storage.film.FilmStorage;
import ru.yandex.practicum.filmorate.storage.user.UserStorage;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FilmServiceRecommendationsTest {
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
    void getRecommendationsThrowsNotFoundWhenUserMissing() {
        when(userStorage.findById(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> filmService.getRecommendations(1L))
                .isInstanceOf(NotFoundException.class);

        verifyNoInteractions(filmStorage);
    }

    @Test
    void getRecommendationsReturnsFilmsFromStorage() {
        Film film = new Film();
        film.setId(3L);
        when(userStorage.findById(1L)).thenReturn(Optional.of(new User()));
        when(filmStorage.findRecommendations(1L)).thenReturn(List.of(film));

        Collection<Film> result = filmService.getRecommendations(1L);

        assertThat(result).containsExactly(film);
        verify(filmStorage).findRecommendations(1L);
    }
}
