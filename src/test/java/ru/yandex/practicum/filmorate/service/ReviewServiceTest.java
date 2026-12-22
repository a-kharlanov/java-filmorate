package ru.yandex.practicum.filmorate.service;

import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.jdbc.JdbcTest;
import org.springframework.context.annotation.Import;
import ru.yandex.practicum.filmorate.exception.NotFoundException;
import ru.yandex.practicum.filmorate.exception.ValidationException;
import ru.yandex.practicum.filmorate.model.Film;
import ru.yandex.practicum.filmorate.model.Review;
import ru.yandex.practicum.filmorate.model.User;
import ru.yandex.practicum.filmorate.storage.event.EventDbStorage;
import ru.yandex.practicum.filmorate.storage.film.FilmDbStorage;
import ru.yandex.practicum.filmorate.storage.review.ReviewDbStorage;
import ru.yandex.practicum.filmorate.storage.user.UserDbStorage;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@JdbcTest
@AutoConfigureTestDatabase
@Import({EventDbStorage.class, ReviewService.class, ReviewDbStorage.class, FilmDbStorage.class, UserDbStorage.class})
@RequiredArgsConstructor(onConstructor_ = @Autowired)
class ReviewServiceTest {
    private final ReviewService reviewService;
    private final FilmDbStorage filmStorage;
    private final UserDbStorage userStorage;

    private Film newFilm(String name) {
        Film film = new Film();
        film.setName(name);
        film.setDescription("Описание");
        film.setReleaseDate(LocalDate.of(2000, 1, 1));
        film.setDuration(100);
        return filmStorage.create(film);
    }

    private User newUser(String login) {
        User user = new User();
        user.setEmail(login + "@mail.ru");
        user.setLogin(login);
        user.setName(login);
        return userStorage.create(user);
    }

    private Review review(long userId, long filmId) {
        Review review = new Review();
        review.setContent("Текст отзыва");
        review.setIsPositive(true);
        review.setUserId(userId);
        review.setFilmId(filmId);
        return review;
    }

    @Test
    void createReturnsZeroUsefulAndLikeChangesIt() {
        Film film = newFilm("Фильм");
        User author = newUser("author");
        User voter = newUser("voter");

        Review created = reviewService.create(review(author.getId(), film.getId()));
        assertThat(created.getUseful()).isZero();
        assertThat(created.getReviewId()).isPositive();

        reviewService.addLike(created.getReviewId(), voter.getId());
        assertThat(reviewService.getById(created.getReviewId()).getUseful()).isEqualTo(1);

        reviewService.removeLike(created.getReviewId(), voter.getId());
        assertThat(reviewService.getById(created.getReviewId()).getUseful()).isZero();
    }

    @Test
    void createWithUnknownFilmThrowsNotFound() {
        User author = newUser("author");
        assertThatThrownBy(() -> reviewService.create(review(author.getId(), 999L)))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void createWithUnknownUserThrowsNotFound() {
        Film film = newFilm("Фильм");
        assertThatThrownBy(() -> reviewService.create(review(999L, film.getId())))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void getByIdUnknownThrowsNotFound() {
        assertThatThrownBy(() -> reviewService.getById(999L))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void findAllWithUnknownFilmThrowsNotFound() {
        assertThatThrownBy(() -> reviewService.findAll(999L, 10))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void findAllWithNonPositiveCountThrowsValidation() {
        assertThatThrownBy(() -> reviewService.findAll(null, 0))
                .isInstanceOf(ValidationException.class);
        assertThatThrownBy(() -> reviewService.findAll(null, -1))
                .isInstanceOf(ValidationException.class);
    }

    @Test
    void addLikeWithUnknownReviewOrUserThrowsNotFound() {
        Film film = newFilm("Фильм");
        User author = newUser("author");
        Review created = reviewService.create(review(author.getId(), film.getId()));

        assertThatThrownBy(() -> reviewService.addLike(999L, author.getId()))
                .isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> reviewService.addLike(created.getReviewId(), 999L))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void deleteRemovesReviewAndSecondDeleteThrowsNotFound() {
        Film film = newFilm("Фильм");
        User author = newUser("author");
        Review created = reviewService.create(review(author.getId(), film.getId()));

        reviewService.delete(created.getReviewId());

        assertThatThrownBy(() -> reviewService.getById(created.getReviewId()))
                .isInstanceOf(NotFoundException.class);
    }
}