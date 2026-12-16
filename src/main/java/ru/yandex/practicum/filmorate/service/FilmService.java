package ru.yandex.practicum.filmorate.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import ru.yandex.practicum.filmorate.exception.NotFoundException;
import ru.yandex.practicum.filmorate.exception.ValidationException;
import ru.yandex.practicum.filmorate.model.Film;
import ru.yandex.practicum.filmorate.storage.director.DirectorStorage;
import ru.yandex.practicum.filmorate.storage.film.FilmStorage;
import ru.yandex.practicum.filmorate.storage.user.UserStorage;

import java.util.Collection;

@Slf4j
@Service
public class FilmService {
    private final FilmStorage filmStorage;
    private final UserStorage userStorage;
    private final DirectorStorage directorStorage;

    public FilmService(FilmStorage filmStorage, UserStorage userStorage, DirectorStorage directorStorage) {
        this.filmStorage = filmStorage;
        this.userStorage = userStorage;
        this.directorStorage = directorStorage;
    }

    public Collection<Film> findAll() {
        return filmStorage.findAll();
    }

    public Film getById(long id) {
        return filmStorage.findById(id)
                .orElseThrow(() -> {
                    log.warn("Фильм с id = {} не найден", id);
                    return new NotFoundException("Фильм с id = " + id + " не найден");
                });
    }

    public Film create(Film film) {
        log.info("Создание фильма: {}", film);
        Film created = filmStorage.create(film);
        log.info("Фильм создан, id = {}", created.getId());
        return created;
    }

    public Film update(Film newFilm) {
        log.info("Обновление фильма: {}", newFilm);
        getById(newFilm.getId());
        Film updated = filmStorage.update(newFilm);
        log.info("Фильм обновлён, id = {}", updated.getId());
        return updated;
    }

    public void addLike(long filmId, long userId) {
        getById(filmId);
        checkUserExists(userId);
        filmStorage.addLike(filmId, userId);
        log.info("Пользователь {} поставил лайк фильму {}", userId, filmId);
    }

    public void removeLike(long filmId, long userId) {
        getById(filmId);
        checkUserExists(userId);
        filmStorage.removeLike(filmId, userId);
        log.info("Пользователь {} убрал лайк у фильма {}", userId, filmId);
    }

    public Collection<Film> getPopular(int count) {
        if (count <= 0) {
            log.warn("Некорректное значение count = {}", count);
            throw new ValidationException("Параметр count должен быть положительным");
        }
        return filmStorage.findPopular(count);
    }

    public Collection<Film> getCommon(long userId, long friendId) {
        checkUserExists(userId);
        checkUserExists(friendId);
        log.info("Получение общих фильмов для пользователей {} и {}", userId, friendId);
        return filmStorage.findCommon(userId, friendId);
    }

    public Collection<Film> getFilmsByDirector(long directorId, String sortBy) {
        if (directorStorage.findById(directorId).isEmpty()) {
            log.warn("Режиссёр с id = {} не найден", directorId);
            throw new NotFoundException("Режиссёр с id = " + directorId + " не найден");
        }
        String sort = sortBy == null ? "" : sortBy.trim().toLowerCase();
        return switch (sort) {
            case "year" -> filmStorage.findByDirectorSortedByYear(directorId);
            case "likes" -> filmStorage.findByDirectorSortedByLikes(directorId);
            default -> {
                log.warn("Некорректное значение sortBy = {}", sortBy);
                throw new ValidationException("Параметр sortBy должен принимать значения year или likes");
            }
        };
    }

    private void checkUserExists(long userId) {
        if (userStorage.findById(userId).isEmpty()) {
            log.warn("Пользователь с id = {} не найден", userId);
            throw new NotFoundException("Пользователь с id = " + userId + " не найден");
        }
    }
}