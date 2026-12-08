package com.cmart.billing.controller;

import com.cmart.billing.dto.AddQrCodeRequest;
import com.cmart.billing.entity.ScanedQrcod;
import com.cmart.billing.repository.ScanedQrcodRepository;
import com.cmart.billing.session.LoginSessionContext;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api")
@CrossOrigin(origins = "*")
public class ScanQrCodeController {

    private final ScanedQrcodRepository scanedQrcodRepository;

    public ScanQrCodeController(ScanedQrcodRepository scanedQrcodRepository) {
        this.scanedQrcodRepository = scanedQrcodRepository;
    }

    @PostMapping("/add-qrcode")
    public ResponseEntity<?> addQrCode(@RequestBody AddQrCodeRequest request) {
        String code = request != null && request.getQ_rcode() != null
                ? request.getQ_rcode().trim()
                : "";

        if (code.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("message", "q_rcode is required"));
        }

        if (scanedQrcodRepository.existsByqRcode(code)) {
            Map<String, Object> dupResp = new LinkedHashMap<>();
            dupResp.put("alreadySaved", true);
            dupResp.put("q_rcode", code);
            dupResp.put("message", "Ye already saved QR code hai");
            return ResponseEntity.status(HttpStatus.CONFLICT).body(dupResp);
        }

        Long sessionUserId = LoginSessionContext.getCurrentUserId();
        Long resolvedUserId = sessionUserId != null
                ? sessionUserId
                : (request.getUserid() != null ? request.getUserid() : 1L);

        ScanedQrcod entity = new ScanedQrcod();
        entity.setqRcode(code);
        entity.setDateTime(
                request.getDate_time() != null ? request.getDate_time() : System.currentTimeMillis()
        );
        entity.setStatus(request.getStatus() != null ? request.getStatus() : 0);
        entity.setUserid(resolvedUserId);

        ScanedQrcod saved = scanedQrcodRepository.save(entity);
        return ResponseEntity.status(HttpStatus.CREATED).body(saved);
    }
}