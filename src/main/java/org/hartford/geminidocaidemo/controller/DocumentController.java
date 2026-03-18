package org.hartford.geminidocaidemo.controller;

import org.hartford.geminidocaidemo.model.JobStatus;
import org.hartford.geminidocaidemo.service.DocumentProcessingService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/documents")
public class DocumentController {

    private static final Logger log = LoggerFactory.getLogger(DocumentController.class);
    private static final List<String> ALLOWED_TYPES = List.of("application/pdf", "image/png", "image/jpeg");
    private static final long MAX_SIZE = 10 * 1024 * 1024; // 10MB

    private final DocumentProcessingService processingService;

    public DocumentController(DocumentProcessingService processingService) {
        this.processingService = processingService;
    }

    // Phase 2 & 5: Single file upload → async job
    @PostMapping("/upload")
    public ResponseEntity<?> upload(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "docType", defaultValue = "general") String docType) {

        ResponseEntity<?> validation = validateFile(file);
        if (validation != null) return validation;

        log.info("Received file={} size={} docType={}", file.getOriginalFilename(), file.getSize(), docType);
        String jobId = processingService.submitJob(file, docType);
        return ResponseEntity.accepted().body(Map.of("jobId", jobId, "status", "PENDING"));
    }

    // Phase 6: Multi-document upload
    @PostMapping("/upload/batch")
    public ResponseEntity<?> uploadBatch(
            @RequestParam("files") MultipartFile[] files,
            @RequestParam(value = "docType", defaultValue = "general") String docType) {

        List<Map<String, String>> jobs = Arrays.stream(files)
            .filter(f -> validateFile(f) == null)
            .map(f -> {
                String jobId = processingService.submitJob(f, docType);
                log.info("Batch job submitted: file={} jobId={}", f.getOriginalFilename(), jobId);
                return Map.of("jobId", jobId, "fileName", f.getOriginalFilename(), "status", "PENDING");
            })
            .toList();

        return ResponseEntity.accepted().body(Map.of("jobs", jobs));
    }

    // Phase 5: Poll job status
    @GetMapping("/status/{jobId}")
    public ResponseEntity<?> status(@PathVariable String jobId) {
        JobStatus job = processingService.getStatus(jobId);
        if (job == null)
            return ResponseEntity.notFound().build();
        return ResponseEntity.ok(job);
    }

    private ResponseEntity<?> validateFile(MultipartFile file) {
        if (file.isEmpty())
            return ResponseEntity.badRequest().body(Map.of("error", "File is empty"));
        if (file.getSize() > MAX_SIZE)
            return ResponseEntity.badRequest().body(Map.of("error", "File exceeds 10MB limit"));
        String contentType = file.getContentType();
        if (contentType == null || !ALLOWED_TYPES.contains(contentType))
            return ResponseEntity.badRequest().body(Map.of("error", "Unsupported file type: " + contentType));
        return null;
    }
}
