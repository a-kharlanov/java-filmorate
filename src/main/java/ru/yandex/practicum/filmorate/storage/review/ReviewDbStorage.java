package ru.yandex.practicum.filmorate.storage.review;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.simple.SimpleJdbcInsert;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import ru.yandex.practicum.filmorate.model.Review;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public class ReviewDbStorage implements ReviewStorage {
    private static final String SELECT_REVIEWS =
            "SELECT r.id, r.content, r.is_positive, r.user_id, r.film_id, "
                    + "COALESCE(SUM(CASE WHEN rl.is_like = TRUE THEN 1 "
                    + "WHEN rl.is_like = FALSE THEN -1 ELSE 0 END), 0) AS useful "
                    + "FROM reviews r LEFT JOIN review_likes rl ON rl.review_id = r.id ";

    private static final String GROUP_BY_REVIEW =
            " GROUP BY r.id, r.content, r.is_positive, r.user_id, r.film_id ";
    private static final String ORDER_BY_USEFUL = " ORDER BY useful DESC, r.id";

    private static final RowMapper<Review> MAPPER = (rs, rowNum) -> {
        Review review = new Review();
        review.setReviewId(rs.getLong("id"));
        review.setContent(rs.getString("content"));
        review.setIsPositive(rs.getBoolean("is_positive"));
        review.setUserId(rs.getLong("user_id"));
        review.setFilmId(rs.getLong("film_id"));
        review.setUseful(rs.getInt("useful"));
        return review;
    };

    private final JdbcTemplate jdbc;

    public ReviewDbStorage(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<Review> findById(long id) {
        return jdbc.query(SELECT_REVIEWS + " WHERE r.id = ? " + GROUP_BY_REVIEW, MAPPER, id)
                .stream()
                .findFirst();
    }

    @Override
    public Collection<Review> findAll(Long filmId, int count) {
        if (filmId == null) {
            return jdbc.query(SELECT_REVIEWS + GROUP_BY_REVIEW + ORDER_BY_USEFUL + " LIMIT ?",
                    MAPPER, count);
        }
        return jdbc.query(SELECT_REVIEWS + " WHERE r.film_id = ? " + GROUP_BY_REVIEW + ORDER_BY_USEFUL
                + " LIMIT ?", MAPPER, filmId, count);
    }

    @Override
    public Review create(Review review) {
        long id = new SimpleJdbcInsert(jdbc)
                .withTableName("reviews")
                .usingGeneratedKeyColumns("id")
                .executeAndReturnKey(new MapSqlParameterSource()
                        .addValue("content", review.getContent())
                        .addValue("is_positive", review.getIsPositive())
                        .addValue("user_id", review.getUserId())
                        .addValue("film_id", review.getFilmId()))
                .longValue();
        review.setReviewId(id);
        review.setUseful(0);
        return review;
    }

    @Override
    public Review update(Review review) {
        jdbc.update("UPDATE reviews SET content = ?, is_positive = ? WHERE id = ?",
                review.getContent(), review.getIsPositive(), review.getReviewId());
        return findById(review.getReviewId()).orElseThrow();
    }

    @Override
    public void delete(long id) {
        jdbc.update("DELETE FROM reviews WHERE id = ?", id);
    }

    @Override
    @Transactional
    public void addLike(long reviewId, long userId) {
        upsertVote(reviewId, userId, true);
    }

    @Override
    @Transactional
    public void addDislike(long reviewId, long userId) {
        upsertVote(reviewId, userId, false);
    }

    @Override
    @Transactional
    public void removeLike(long reviewId, long userId) {
        jdbc.update("DELETE FROM review_likes WHERE review_id = ? AND user_id = ?", reviewId, userId);
    }

    @Override
    @Transactional
    public void removeDislike(long reviewId, long userId) {
        jdbc.update("DELETE FROM review_likes WHERE review_id = ? AND user_id = ?", reviewId, userId);
    }

    private void upsertVote(long reviewId, long userId, boolean isLike) {
        int updated = jdbc.update(
                "UPDATE review_likes SET is_like = ? WHERE review_id = ? AND user_id = ?",
                isLike, reviewId, userId);
        if (updated == 0) {
            jdbc.update("INSERT INTO review_likes (review_id, user_id, is_like) VALUES (?, ?, ?)",
                    reviewId, userId, isLike);
        }
    }
}