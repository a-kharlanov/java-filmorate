package ru.yandex.practicum.filmorate.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import ru.yandex.practicum.filmorate.exception.NotFoundException;
import ru.yandex.practicum.filmorate.exception.ValidationException;
import ru.yandex.practicum.filmorate.model.Film;
import ru.yandex.practicum.filmorate.storage.film.FilmStorage;
import ru.yandex.practicum.filmorate.storage.user.UserStorage;

import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;

@Slf4j
@Service
public class FilmService {
    private final FilmStorage filmStorage;
    private final UserStorage userStorage;

    @Autowired
    public FilmService(FilmStorage filmStorage, UserStorage userStorage) {
        this.filmStorage = filmStorage;
        this.userStorage = userStorage;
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
        film.setLikes(new HashSet<>());
        Film created = filmStorage.create(film);
        log.info("Фильм создан, id = {}", created.getId());
        return created;
    }

    public Film update(Film newFilm) {
        log.info("Обновление фильма: {}", newFilm);
        Film old = getById(newFilm.getId());
        newFilm.setLikes(old.getLikes());
        Film updated = filmStorage.update(newFilm);
        log.info("Фильм обновлён, id = {}", updated.getId());
        return updated;
    }

    public void addLike(long filmId, long userId) {
        Film film = getById(filmId);
        checkUserExists(userId);
        film.getLikes().add(userId);
        filmStorage.update(film);
        log.info("Пользователь {} поставил лайк фильму {}", userId, filmId);
    }

    public void removeLike(long filmId, long userId) {
        Film film = getById(filmId);
        checkUserExists(userId);
        film.getLikes().remove(userId);
        filmStorage.update(film);
        log.info("Пользователь {} убрал лайк у фильма {}", userId, filmId);
    }

    public Collection<Film> getPopular(int count) {
        if (count <= 0) {
            log.warn("Некорректное значение count = {}", count);
            throw new ValidationException("Параметр count должен быть положительным");
        }
        return filmStorage.findAll().stream()
                .sorted(Comparator.comparingInt((Film f) -> f.getLikes().size()).reversed())
                .limit(count)
                .toList();
    }

    private void checkUserExists(long userId) {
        if (userStorage.findById(userId).isEmpty()) {
            log.warn("Пользователь с id = {} не найден", userId);
            throw new NotFoundException("Пользователь с id = " + userId + " не найден");
        }
    }
}
