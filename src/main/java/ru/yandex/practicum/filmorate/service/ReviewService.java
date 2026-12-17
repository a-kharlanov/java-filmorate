package ru.yandex.practicum.filmorate.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import ru.yandex.practicum.filmorate.exception.NotFoundException;
import ru.yandex.practicum.filmorate.exception.ValidationException;
import ru.yandex.practicum.filmorate.model.Review;
import ru.yandex.practicum.filmorate.storage.film.FilmStorage;
import ru.yandex.practicum.filmorate.storage.review.ReviewStorage;
import ru.yandex.practicum.filmorate.storage.user.UserStorage;

import java.util.Collection;

@Slf4j
@Service
public class ReviewService {
    private static final int DEFAULT_COUNT = 10;

    private final ReviewStorage reviewStorage;
    private final UserStorage userStorage;
    private final FilmStorage filmStorage;

    public ReviewService(ReviewStorage reviewStorage, UserStorage userStorage, FilmStorage filmStorage) {
        this.reviewStorage = reviewStorage;
        this.userStorage = userStorage;
        this.filmStorage = filmStorage;
    }

    public Review getById(long id) {
        return reviewStorage.findById(id)
                .orElseThrow(() -> {
                    log.warn("Отзыв с id = {} не найден", id);
                    return new NotFoundException("Отзыв с id = " + id + " не найден");
                });
    }

    public Collection<Review> findAll(Long filmId, Integer count) {
        if (filmId != null && filmStorage.findById(filmId).isEmpty()) {
            log.warn("Фильм с id = {} не найден", filmId);
            throw new NotFoundException("Фильм с id = " + filmId + " не найден");
        }
        int limit = count == null ? DEFAULT_COUNT : count;
        if (limit <= 0) {
            log.warn("Некорректное значение count = {}", limit);
            throw new ValidationException("Параметр count должен быть положительным");
        }
        return reviewStorage.findAll(filmId, limit);
    }

    public Review create(Review review) {
        log.info("Создание отзыва: {}", review);
        checkUserExists(review.getUserId());
        checkFilmExists(review.getFilmId());
        Review created = reviewStorage.create(review);
        log.info("Отзыв создан, id = {}", created.getReviewId());
        return created;
    }

    public Review update(Review newReview) {
        log.info("Обновление отзыва: {}", newReview);
        getById(newReview.getReviewId());
        Review updated = reviewStorage.update(newReview);
        log.info("Отзыв обновлён, id = {}", updated.getReviewId());
        return updated;
    }

    public void delete(long id) {
        getById(id);
        reviewStorage.delete(id);
        log.info("Отзыв удалён, id = {}", id);
    }

    public void addLike(long reviewId, long userId) {
        getById(reviewId);
        checkUserExists(userId);
        reviewStorage.addLike(reviewId, userId);
        log.info("Пользователь {} поставил лайк отзыву {}", userId, reviewId);
    }

    public void addDislike(long reviewId, long userId) {
        getById(reviewId);
        checkUserExists(userId);
        reviewStorage.addDislike(reviewId, userId);
        log.info("Пользователь {} поставил дизлайк отзыву {}", userId, reviewId);
    }

    public void removeLike(long reviewId, long userId) {
        getById(reviewId);
        checkUserExists(userId);
        reviewStorage.removeLike(reviewId, userId);
        log.info("Пользователь {} удалил лайк/дизлайк отзыва {}", userId, reviewId);
    }

    public void removeDislike(long reviewId, long userId) {
        getById(reviewId);
        checkUserExists(userId);
        reviewStorage.removeDislike(reviewId, userId);
        log.info("Пользователь {} удалил дизлайк/лайк отзыва {}", userId, reviewId);
    }

    private void checkUserExists(Long userId) {
        if (userId == null || userStorage.findById(userId).isEmpty()) {
            log.warn("Пользователь с id = {} не найден", userId);
            throw new NotFoundException("Пользователь с id = " + userId + " не найден");
        }
    }

    private void checkFilmExists(Long filmId) {
        if (filmId == null || filmStorage.findById(filmId).isEmpty()) {
            log.warn("Фильм с id = {} не найден", filmId);
            throw new NotFoundException("Фильм с id = " + filmId + " не найден");
        }
    }
}