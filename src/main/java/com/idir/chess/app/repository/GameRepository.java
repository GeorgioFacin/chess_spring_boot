package com.idir.chess.app.repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class GameRepository {

    private final JdbcClient jdbcClient;

    public GameRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    public void initSchema() {
        jdbcClient.sql("""
                CREATE TABLE IF NOT EXISTS games (
                    username VARCHAR(50) NOT NULL DEFAULT 'limotaz',
                    uuid VARCHAR(64) NOT NULL,
                    timestamp VARCHAR(32) NULL,
                    time_class VARCHAR(32) NULL,
                    PRIMARY KEY (username, uuid)
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
                """).update();

    }

    public int insertIgnore(String username, String uuid, String timestamp, String timeClass) {
        return jdbcClient.sql("""
                INSERT IGNORE INTO games (username, uuid, timestamp, time_class)
                VALUES (:username, :uuid, :timestamp, :timeClass)
                """)
                .param("username", username)
                .param("uuid", uuid)
                .param("timestamp", timestamp)
                .param("timeClass", timeClass)
                .update();
    }

    public List<GameRow> findGames(String username, String timeClass) {
        StringBuilder sql = new StringBuilder("""
                SELECT uuid, timestamp, time_class
                FROM games
                WHERE username = :username
                """);
        boolean filterTimeClass = timeClass != null && !timeClass.isBlank() && !"all".equals(timeClass);
        if (filterTimeClass) {
            sql.append(" AND time_class = :timeClass");
        }
        sql.append(" ORDER BY CAST(timestamp AS UNSIGNED) DESC");

        var spec = jdbcClient.sql(sql.toString()).param("username", username);
        if (filterTimeClass) {
            spec = spec.param("timeClass", timeClass);
        }
        return spec.query(this::mapRow).list();
    }

    public Map<String, Integer> countByTimeClass(String username) {
        List<Map<String, @Nullable Object>> rows = jdbcClient.sql("""
                SELECT time_class, COUNT(*) AS cnt
                FROM games
                WHERE username = :username
                GROUP BY time_class
                """)
                .param("username", username)
                .query()
                .listOfRows();

        Map<String, Integer> counts = new LinkedHashMap<>();
        for (Map<String, Object> row : rows) {
            String key = row.get("time_class") != null ? row.get("time_class").toString() : null;
            int cnt = ((Number) row.get("cnt")).intValue();
            counts.put(key, cnt);
        }
        return counts;
    }

    private GameRow mapRow(ResultSet rs, int rowNum) throws SQLException {
        return new GameRow(
                rs.getString("uuid"),
                rs.getString("timestamp"),
                rs.getString("time_class")
        );
    }

    public record GameRow(String uuid, String timestamp, String timeClass) {}
}
