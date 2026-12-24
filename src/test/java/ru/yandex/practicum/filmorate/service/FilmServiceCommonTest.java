package ru.yandex.practicum.filmorate.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.yandex.practicum.filmorate.exception.NotFoundException;
import ru.yandex.practicum.filmorate.model.User;
import ru.yandex.practicum.filmorate.storage.director.DirectorStorage;
import ru.yandex.practicum.filmorate.storage.event.EventStorage;
import ru.yandex.practicum.filmorate.storage.film.FilmStorage;
import ru.yandex.practicum.filmorate.storage.user.UserStorage;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FilmServiceCommonTest {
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
    void getCommonThrowsNotFoundWhenUserMissing() {
        when(userStorage.findById(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> filmService.getCommon(1L, 2L))
                .isInstanceOf(NotFoundException.class);

        verify(userStorage).findById(1L);
        verifyNoInteractions(filmStorage);
    }

    @Test
    void getCommonThrowsNotFoundWhenFriendMissing() {
        when(userStorage.findById(1L)).thenReturn(Optional.of(new User()));
        when(userStorage.findById(2L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> filmService.getCommon(1L, 2L))
                .isInstanceOf(NotFoundException.class);

        verify(userStorage).findById(1L);
        verify(userStorage).findById(2L);
        verifyNoInteractions(filmStorage);
    }
}
