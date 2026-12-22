package com.radar.fiscal.efos.api;

import com.radar.fiscal.efos.application.EfosImportService;
import com.radar.fiscal.efos.application.EfosImportThrottle;
import com.radar.fiscal.efos.domain.EfosRecord;
import com.radar.fiscal.efos.domain.WatchlistRfc;
import com.radar.fiscal.efos.infrastructure.EfosRecordRepository;
import com.radar.fiscal.efos.infrastructure.WatchlistRfcRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1")
public class EfosController {
    private final EfosImportService importService;
    private final EfosRecordRepository recordRepository;
    private final WatchlistRfcRepository watchlistRepository;

    public EfosController(EfosImportService importService, EfosRecordRepository recordRepository,
                          WatchlistRfcRepository watchlistRepository) {
        this.importService=importService; this.recordRepository=recordRepository; this.watchlistRepository=watchlistRepository;
    }

    @PostMapping("/efos/imports/69b")
    public Map<String,Object> import69b() {
        EfosImportService.ImportResult result=importService.importNow();
        return Map.of("status","OK","message","Importación 69-B procesada","data",result);
    }

    @GetMapping("/efos/imports/69b/status")
    public EfosImportThrottle.ImportStatus import69bStatus() {
        return importService.getImportStatus();
    }

    @GetMapping("/efos/rfc/{rfc}")
    public Map<String,Object> history(@PathVariable String rfc) {
        String normalized=rfc.toUpperCase().replaceAll("[^A-Z0-9Ñ&]","");
        List<EfosRecord> history=recordRepository.findByRfcOrderByFechaPublicacionDesc(normalized);
        return Map.of("status","OK","message","Historial 69-B","data",history);
    }

    @GetMapping("/watchlist")
    public Map<String,Object> watchlist() {
        List<WatchlistRfc> active=watchlistRepository.findAll().stream().filter(WatchlistRfc::isActivo).toList();
        return Map.of("status","OK","message","RFCs vigilados","data",active);
    }

    @PostMapping("/watchlist")
    public Map<String,Object> addWatchlist(@RequestBody WatchlistRequest request) {
        String normalized=request.rfc().toUpperCase().replaceAll("[^A-Z0-9Ñ&]","");
        WatchlistRfc saved=watchlistRepository.findByRfc(normalized)
            .map(existing -> { existing.setActivo(true); return watchlistRepository.save(existing); })
            .orElseGet(() -> watchlistRepository.save(new WatchlistRfc(normalized,request.motivo())));
        return Map.of("status","OK","message","RFC agregado a la watchlist","data",saved);
    }

    @DeleteMapping("/watchlist/{rfc}")
    public ResponseEntity<Map<String,Object>> removeWatchlist(@PathVariable String rfc) {
        String normalized=rfc.toUpperCase().replaceAll("[^A-Z0-9Ñ&]","");
        return watchlistRepository.findByRfc(normalized).map(item -> {
            item.setActivo(false); watchlistRepository.save(item);
            return ResponseEntity.ok(Map.of("status","OK","message","RFC desactivado","data",item));
        }).orElseGet(() -> ResponseEntity.status(404).body(Map.of("status","NOT_FOUND","message","RFC no encontrado","data",Map.of())));
    }

    public record WatchlistRequest(String rfc, String motivo) {}
}
