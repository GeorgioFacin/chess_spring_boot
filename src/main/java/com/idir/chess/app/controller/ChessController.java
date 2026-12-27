package com.idir.chess.app.controller;

import com.idir.chess.app.dto.ChessDtos.GamesResponse;
import com.idir.chess.app.dto.ChessDtos.SyncResult;
import com.idir.chess.app.service.ChessSyncService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@Validated
public class ChessController {

    private final ChessSyncService syncService;

    public ChessController(ChessSyncService syncService) {
        this.syncService = syncService;
    }

    @PostMapping("/sync")
    public SyncResult syncGames(
            @RequestParam(defaultValue = "limotaz") String username,
            @RequestParam(defaultValue = "2026") @Min(2007) @Max(2100) int year,
            @RequestParam(defaultValue = "12") @Min(1) @Max(12) int month
    ) {
        return syncService.syncChessComGames(username, year, month);
    }

    @GetMapping("/games")
    public GamesResponse listGames(
            @RequestParam(defaultValue = "limotaz") String username,
            @RequestParam(required = false) String time_class,
            @RequestParam(required = false) @Min(2007) @Max(2100) Integer year,
            @RequestParam(required = false) @Min(1) @Max(12) Integer month,
            @RequestParam(defaultValue = "false") boolean sync
    ) {
        return syncService.listGames(username, time_class, year, month, sync);
    }
}
