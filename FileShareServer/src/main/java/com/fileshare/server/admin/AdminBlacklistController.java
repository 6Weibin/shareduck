package com.fileshare.server.admin;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理端 IP 黑名单接口。
 *
 * @author by AI.Coding
 */
@RestController
@RequestMapping("/api/admin/blacklist")
public class AdminBlacklistController {

    private final BlacklistService blacklistService;

    public AdminBlacklistController(BlacklistService blacklistService) {
        this.blacklistService = blacklistService;
    }

    @GetMapping
    public List<BlacklistResponse> list() {
        return blacklistService.list();
    }

    @PostMapping
    public ResponseEntity<BlacklistResponse> add(@RequestBody(required = false) BlacklistRequest requestBody) {
        return ResponseEntity.ok(blacklistService.add(requestBody));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> remove(@PathVariable Long id) {
        blacklistService.remove(id);
        return ResponseEntity.noContent().build();
    }
}
