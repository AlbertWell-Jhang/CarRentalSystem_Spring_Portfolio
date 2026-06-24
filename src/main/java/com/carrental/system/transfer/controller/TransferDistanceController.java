package com.carrental.system.transfer.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;
import org.springframework.beans.factory.annotation.Value;

import java.net.URI;

@RestController
@RequestMapping("/api/distance")
@CrossOrigin(origins = "http://localhost:5173") // 允許 Vue 呼叫
public class TransferDistanceController {

    @Value("${google.maps.api.key}")
    private String apiKey;

    @GetMapping
    public ResponseEntity<String> getDistance(@RequestParam String origins, @RequestParam String destinations) {
        // 使用 UriComponentsBuilder 正確組裝 URL，確保中文字/空格等字元都被 URL 編碼
        URI uri = UriComponentsBuilder
                .fromUriString("https://maps.googleapis.com/maps/api/distancematrix/json")
                .queryParam("origins", origins)
                .queryParam("destinations", destinations)
                .queryParam("language", "zh-TW")
                .queryParam("key", apiKey)
                .build()
                .encode()
                .toUri();

        RestTemplate restTemplate = new RestTemplate();
        String response = restTemplate.getForObject(uri, String.class);
        return ResponseEntity.ok(response);
    }
}
