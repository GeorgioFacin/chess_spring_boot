package com.idir.chess.app.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import java.util.Map;

public final class ChessDtos {
    private ChessDtos() {}

    public record SyncResult(
            String username,
            int year,
            int month,
            int fetched,
            int inserted
    ) {}

    public record GameItem(
            String uuid,
            String timestamp,
            @JsonProperty("date_utc") String dateUtc,
            @JsonProperty("time_class") String timeClass
    ) {}

    public record GamesResponse(
            String username,
            int total,
            Map<String, Integer> counts,
            List<GameItem> games
    ) {}

    public record ChessComGamesPayload(List<ChessComGame> games) {}

    public record ChessComGame(
            String uuid,
            @JsonProperty("end_time") Long endTime,
            @JsonProperty("time_class") String timeClass
    ) {}
}
