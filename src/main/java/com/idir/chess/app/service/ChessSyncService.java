package com.idir.chess.app.service;


import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import com.idir.chess.app.dto.ChessDtos;
import com.idir.chess.app.repository.GameRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ChessSyncService {

    private static final Logger log = LoggerFactory.getLogger(ChessSyncService.class);
    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[A-Za-z0-9_-]{1,50}$");
    private static final DateTimeFormatter UTC_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm 'UTC'").withZone(ZoneOffset.UTC);

    private final GameRepository repository;
    private final RestClient chessComRestClient;

    public ChessSyncService(GameRepository repository, RestClient chessComRestClient) {
        this.repository = repository;
        this.chessComRestClient = chessComRestClient;
    }

    public String validateUsername(String username) {
        String cleaned = username == null ? "" : username.trim().toLowerCase();
        if (!USERNAME_PATTERN.matcher(cleaned).matches()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ungültiger Benutzername.");
        }
        return cleaned;
    }

    @Transactional
    public ChessDtos.SyncResult syncChessComGames(String username, Integer year, Integer month) {
        String user = validateUsername(username);
        LocalDate nowUtc = LocalDate.now(ZoneOffset.UTC);
        int y = year != null ? year : nowUtc.getYear();
        int m = month != null ? month : nowUtc.getMonthValue();

        ChessDtos.ChessComGamesPayload payload;
        try {
            payload = chessComRestClient.get()
                    .uri("/player/{user}/games/{year}/{month}", user, y, String.format("%02d", m))
                    .retrieve()
                    .body(ChessDtos.ChessComGamesPayload.class);
        } catch (RestClientResponseException ex) {
            if (ex.getStatusCode().value() == 404) {
                return new ChessDtos.SyncResult(user, y, m, 0, 0);
            }
            log.warn("Warnung: Chess.com Sync für '{}' fehlgeschlagen: {}", user, ex.getMessage());
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Chess.com API nicht erreichbar.");
        } catch (Exception ex) {
            log.warn("Warnung: Chess.com Sync für '{}' fehlgeschlagen: {}", user, ex.getMessage());
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Chess.com API nicht erreichbar.");
        }

        List<ChessDtos.ChessComGame> games = (payload != null && payload.games() != null)
                ? payload.games()
                : List.of();

        int inserted = 0;
        for (ChessDtos.ChessComGame game : games) {
            if (game.uuid() == null || game.uuid().isBlank()) {
                continue;
            }
            String timestamp = game.endTime() != null ? game.endTime().toString() : null;
            inserted += repository.insertIgnore(user, game.uuid(), timestamp, game.timeClass());
        }

        return new ChessDtos.SyncResult(user, y, m, games.size(), inserted);
    }

    public ChessDtos.GamesResponse listGames(
            String username,
            String timeClass,
            Integer year,
            Integer month,
            boolean sync
    ) {
        String user = validateUsername(username);
        if (sync) {
            syncChessComGames(user, year, month);
        }

        List<GameRepository.GameRow> rows = repository.findGames(user, timeClass);
        Map<String, Integer> counts = repository.countByTimeClass(user);

        List<ChessDtos.GameItem> items = new ArrayList<>(rows.size());
        for (GameRepository.GameRow row : rows) {
            String ts = row.timestamp();
            String dateUtc;
            try {
                long epochSeconds = Long.parseLong(ts);
                dateUtc = UTC_FORMATTER.format(Instant.ofEpochSecond(epochSeconds));
            } catch (NumberFormatException | NullPointerException ex) {
                dateUtc = String.valueOf(ts);
            }
            items.add(new ChessDtos.GameItem(row.uuid(), ts, dateUtc, row.timeClass()));
        }

        int total = counts.values().stream().mapToInt(Integer::intValue).sum();
        return new ChessDtos.GamesResponse(user, total, counts, items);
    }

    @Bean
    ApplicationRunner startupSync(
            @Value("${app.chess.default-username}") String defaultUsername,
            @Value("${app.chess.default-year}") int defaultYear,
            @Value("${app.chess.default-month}") int defaultMonth
    ) {
        return args -> {
            repository.initSchema();
            try {
                syncChessComGames(defaultUsername, defaultYear, defaultMonth);
            } catch (ResponseStatusException ignored) {
                // Match FastAPI lifespan behavior: do not block startup on sync failure
            }
        };
    }
}
