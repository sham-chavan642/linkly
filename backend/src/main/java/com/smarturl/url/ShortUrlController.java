package com.smarturl.url;

import com.smarturl.url.UrlDtos.ActiveUpdateRequest;
import com.smarturl.url.UrlDtos.CreateUrlRequest;
import com.smarturl.url.UrlDtos.UpdateAliasRequest;
import com.smarturl.url.UrlDtos.UrlResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.net.URI;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Validated
public class ShortUrlController {
    private final ShortUrlService shortUrlService;

    public ShortUrlController(ShortUrlService shortUrlService) {
        this.shortUrlService = shortUrlService;
    }

    @PostMapping("/api/urls")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('USER')")
    public UrlResponse create(Authentication authentication, @Valid @RequestBody CreateUrlRequest request) {
        return shortUrlService.create(ownerId(authentication), request);
    }

    @GetMapping("/api/urls")
    @PreAuthorize("hasRole('USER')")
    public Page<UrlResponse> list(
            Authentication authentication,
            @RequestParam(required = false) @Size(max = 200) String search,
            @RequestParam(defaultValue = "all") String status,
            Pageable pageable) {
        return shortUrlService.list(ownerId(authentication), search, status, pageable);
    }

    @GetMapping("/api/urls/{id}")
    @PreAuthorize("hasRole('USER')")
    public UrlResponse get(Authentication authentication, @PathVariable Long id) {
        return shortUrlService.get(ownerId(authentication), id);
    }

    @GetMapping("/api/urls/{id}/clicks")
    @PreAuthorize("hasRole('USER')")
    public Page<UrlDtos.ClickHistoryItem> clickHistory(
            Authentication authentication, @PathVariable Long id, Pageable pageable) {
        return shortUrlService.clickHistory(ownerId(authentication), id, pageable);
    }

    @PutMapping("/api/urls/{id}/alias")
    @PreAuthorize("hasRole('USER')")
    public UrlResponse updateAlias(Authentication authentication, @PathVariable Long id,
            @Valid @RequestBody UpdateAliasRequest request) {
        return shortUrlService.updateAlias(ownerId(authentication), id, request.customAlias());
    }

    @PatchMapping("/api/urls/{id}/active")
    @PreAuthorize("hasRole('USER')")
    public UrlResponse setActive(Authentication authentication, @PathVariable Long id,
            @Valid @RequestBody ActiveUpdateRequest request) {
        return shortUrlService.setActive(ownerId(authentication), id, request.active());
    }

    @DeleteMapping("/api/urls/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('USER')")
    public void delete(Authentication authentication, @PathVariable Long id) {
        shortUrlService.delete(ownerId(authentication), id);
    }

    @GetMapping("/api/analytics/summary")
    @PreAuthorize("hasRole('USER')")
    public UrlDtos.AnalyticsSummary summary(Authentication authentication) {
        return shortUrlService.summary(ownerId(authentication));
    }

    @GetMapping("/{shortCode:[A-Za-z0-9_-]{4,40}}")
    public ResponseEntity<Void> redirect(@PathVariable String shortCode) {
        String destination = shortUrlService.recordClick(shortCode);
        return ResponseEntity.status(HttpStatus.FOUND).location(URI.create(destination)).build();
    }

    private Long ownerId(Authentication authentication) {
        String email = ((UserDetails) authentication.getPrincipal()).getUsername();
        return shortUrlServiceOwnerId(email);
    }

    private Long shortUrlServiceOwnerId(String email) {
        return shortUrlService.getOwnerId(email);
    }
}
