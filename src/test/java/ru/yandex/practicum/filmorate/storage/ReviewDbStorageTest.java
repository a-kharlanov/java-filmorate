package ru.yandex.practicum.filmorate.storage;

import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.jdbc.JdbcTest;
import org.springframework.context.annotation.Import;
import ru.yandex.practicum.filmorate.model.Film;
import ru.yandex.practicum.filmorate.model.Review;
import ru.yandex.practicum.filmorate.model.User;
import ru.yandex.practicum.filmorate.storage.film.FilmDbStorage;
import ru.yandex.practicum.filmorate.storage.review.ReviewDbStorage;
import ru.yandex.practicum.filmorate.storage.user.UserDbStorage;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@JdbcTest
@AutoConfigureTestDatabase
@Import({ReviewDbStorage.class, FilmDbStorage.class, UserDbStorage.class})
@RequiredArgsConstructor(onConstructor_ = @Autowired)
class ReviewDbStorageTest {
    private final ReviewDbStorage reviewStorage;
    private final FilmDbStorage filmStorage;
    private final UserDbStorage userStorage;

    private Film newFilm(String name) {
        Film film = new Film();
        film.setName(name);
        film.setDescription("Описание " + name);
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

    private Review newReview(String content, boolean positive, long userId, long filmId) {
        Review review = new Review();
        review.setContent(content);
        review.setIsPositive(positive);
        review.setUserId(userId);
        review.setFilmId(filmId);
        return reviewStorage.create(review);
    }

    @Test
    void createReturnsReviewWithZeroUseful() {
        Film film = newFilm("Фильм");
        User author = newUser("author");

        Review created = newReview("Отличный фильм", true, author.getId(), film.getId());

        assertThat(created.getReviewId()).isPositive();
        assertThat(created.getUseful()).isZero();
        assertThat(created.getContent()).isEqualTo("Отличный фильм");
        assertThat(created.getIsPositive()).isTrue();
        assertThat(created.getUserId()).isEqualTo(author.getId());
        assertThat(created.getFilmId()).isEqualTo(film.getId());
    }

    @Test
    void findByIdReturnsSavedReview() {
        Film film = newFilm("Фильм");
        User author = newUser("author");
        Review created = newReview("Текст отзыва", false, author.getId(), film.getId());

        Review found = reviewStorage.findById(created.getReviewId()).orElseThrow();

        assertThat(found.getContent()).isEqualTo("Текст отзыва");
        assertThat(found.getIsPositive()).isFalse();
        assertThat(found.getUseful()).isZero();
        assertThat(found.getFilmId()).isEqualTo(film.getId());
    }

    @Test
    void findByIdReturnsEmptyForUnknownId() {
        assertThat(reviewStorage.findById(999L)).isEmpty();
    }

    @Test
    void updateChangesContentAndIsPositiveButKeepsUseful() {
        Film film = newFilm("Фильм");
        User author = newUser("author");
        User voter = newUser("voter");
        Review created = newReview("Старый текст", true, author.getId(), film.getId());
        reviewStorage.addLike(created.getReviewId(), voter.getId());

        created.setContent("Новый текст");
        created.setIsPositive(false);
        Review updated = reviewStorage.update(created);

        assertThat(updated.getContent()).isEqualTo("Новый текст");
        assertThat(updated.getIsPositive()).isFalse();
        assertThat(updated.getUseful()).isEqualTo(1);
    }

    @Test
    void deleteRemovesReview() {
        Film film = newFilm("Фильм");
        User author = newUser("author");
        Review created = newReview("Удаляемый", true, author.getId(), film.getId());

        reviewStorage.delete(created.getReviewId());

        assertThat(reviewStorage.findById(created.getReviewId())).isEmpty();
    }

    @Test
    void likeIncrementsAndDislikeDecrementsUseful() {
        Film film = newFilm("Фильм");
        User author = newUser("author");
        User u1 = newUser("u1");
        User u2 = newUser("u2");
        Review review = newReview("Текст", true, author.getId(), film.getId());

        reviewStorage.addLike(review.getReviewId(), u1.getId());
        assertThat(reviewStorage.findById(review.getReviewId()).orElseThrow().getUseful()).isEqualTo(1);

        reviewStorage.addDislike(review.getReviewId(), u2.getId());
        assertThat(reviewStorage.findById(review.getReviewId()).orElseThrow().getUseful()).isZero();
    }

    @Test
    void likeTwiceBySameUserCountsOnce() {
        Film film = newFilm("Фильм");
        User author = newUser("author");
        User voter = newUser("voter");
        Review review = newReview("Текст", true, author.getId(), film.getId());

        reviewStorage.addLike(review.getReviewId(), voter.getId());
        reviewStorage.addLike(review.getReviewId(), voter.getId());

        assertThat(reviewStorage.findById(review.getReviewId()).orElseThrow().getUseful()).isEqualTo(1);
    }

    @Test
    void likeThenDislikeChangesVoteSign() {
        Film film = newFilm("Фильм");
        User author = newUser("author");
        User voter = newUser("voter");
        Review review = newReview("Текст", true, author.getId(), film.getId());

        reviewStorage.addLike(review.getReviewId(), voter.getId());
        assertThat(reviewStorage.findById(review.getReviewId()).orElseThrow().getUseful()).isEqualTo(1);

        reviewStorage.addDislike(review.getReviewId(), voter.getId());
        assertThat(reviewStorage.findById(review.getReviewId()).orElseThrow().getUseful()).isEqualTo(-1);
    }

    @Test
    void removeLikeAndRemoveDislikeRemoveVote() {
        Film film = newFilm("Фильм");
        User author = newUser("author");
        User voter = newUser("voter");
        Review review = newReview("Текст", true, author.getId(), film.getId());

        reviewStorage.addDislike(review.getReviewId(), voter.getId());
        assertThat(reviewStorage.findById(review.getReviewId()).orElseThrow().getUseful()).isEqualTo(-1);

        reviewStorage.removeDislike(review.getReviewId(), voter.getId());
        assertThat(reviewStorage.findById(review.getReviewId()).orElseThrow().getUseful()).isZero();

        reviewStorage.addLike(review.getReviewId(), voter.getId());
        assertThat(reviewStorage.findById(review.getReviewId()).orElseThrow().getUseful()).isEqualTo(1);

        reviewStorage.removeLike(review.getReviewId(), voter.getId());
        assertThat(reviewStorage.findById(review.getReviewId()).orElseThrow().getUseful()).isZero();
    }

    @Test
    void findAllFiltersByFilmAndSortsByUsefulDesc() {
        Film f1 = newFilm("Фильм 1");
        Film f2 = newFilm("Фильм 2");
        User author = newUser("author");
        User u1 = newUser("u1");
        User u2 = newUser("u2");

        Review bad = newReview("Плохой", false, author.getId(), f1.getId());
        Review good = newReview("Хороший", true, author.getId(), f1.getId());
        Review other = newReview("Другой фильм", true, author.getId(), f2.getId());

        reviewStorage.addDislike(bad.getReviewId(), u1.getId());
        reviewStorage.addLike(good.getReviewId(), u1.getId());
        reviewStorage.addLike(good.getReviewId(), u2.getId());
        reviewStorage.addLike(other.getReviewId(), u1.getId());

        List<Review> f1Reviews = List.copyOf(reviewStorage.findAll(f1.getId(), 10));
        assertThat(f1Reviews).extracting(Review::getReviewId)
                .containsExactly(good.getReviewId(), bad.getReviewId());
        assertThat(f1Reviews).extracting(Review::getUseful).containsExactly(2, -1);

        List<Review> all = List.copyOf(reviewStorage.findAll(null, 10));
        assertThat(all).extracting(Review::getReviewId)
                .containsExactly(good.getReviewId(), other.getReviewId(), bad.getReviewId());
    }

    @Test
    void findAllRespectsCount() {
        Film film = newFilm("Фильм");
        User author = newUser("author");
        User u1 = newUser("u1");
        User u2 = newUser("u2");

        Review r1 = newReview("Первый", true, author.getId(), film.getId());
        Review r2 = newReview("Второй", true, author.getId(), film.getId());
        Review r3 = newReview("Третий", true, author.getId(), film.getId());

        reviewStorage.addLike(r2.getReviewId(), u1.getId());
        reviewStorage.addLike(r3.getReviewId(), u1.getId());
        reviewStorage.addLike(r3.getReviewId(), u2.getId());

        assertThat(reviewStorage.findAll(film.getId(), 2))
                .extracting(Review::getReviewId)
                .containsExactly(r3.getReviewId(), r2.getReviewId());
    }
}