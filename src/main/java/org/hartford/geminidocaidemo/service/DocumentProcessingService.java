package org.hartford.geminidocaidemo.service;

import org.hartford.geminidocaidemo.model.DocumentResult;
import org.hartford.geminidocaidemo.model.JobStatus;
import org.hartford.geminidocaidemo.model.JobStatus.Status;
import org.hartford.geminidocaidemo.util.ValidationUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class DocumentProcessingService {

    private static final Logger log = LoggerFactory.getLogger(DocumentProcessingService.class);

    private final GeminiService geminiService;
    private final Map<String, JobStatus> jobStore = new ConcurrentHashMap<>();

    public DocumentProcessingService(GeminiService geminiService) {
        this.geminiService = geminiService;
    }

    public String submitJob(MultipartFile file, String docType) {
        String jobId = UUID.randomUUID().toString();
        jobStore.put(jobId, JobStatus.builder()
            .jobId(jobId)
            .status(Status.PENDING)
            .fileName(file.getOriginalFilename())
            .build());
        processAsync(jobId, file, docType);
        return jobId;
    }

    @Async
    public void processAsync(String jobId, MultipartFile file, String docType) {
        updateStatus(jobId, Status.PROCESSING, null, null);
        log.info("[{}] Processing started for file={}", jobId, file.getOriginalFilename());
        try {
            byte[] bytes = file.getBytes();
            String mimeType = resolveMimeType(file.getOriginalFilename());
            DocumentResult result = geminiService.extractFromBytes(bytes, mimeType, docType);

            List<String> validationErrors = ValidationUtil.validate(result);
            if (!validationErrors.isEmpty()) {
                log.warn("[{}] Validation errors: {}", jobId, validationErrors);
                result = DocumentResult.builder()
                    .name(result.getName())
                    .policyNumber(result.getPolicyNumber())
                    .date(result.getDate())
                    .confidence(result.getConfidence())
                    .documentType(docType)
                    .error("Validation: " + String.join("; ", validationErrors))
                    .build();
            } else {
                result = DocumentResult.builder()
                    .name(result.getName())
                    .policyNumber(result.getPolicyNumber())
                    .date(result.getDate())
                    .confidence(result.getConfidence())
                    .documentType(docType)
                    .build();
            }

            log.info("[{}] Processing completed", jobId);
            updateStatus(jobId, Status.COMPLETED, result, null);
        } catch (Exception e) {
            log.error("[{}] Processing failed: {}", jobId, e.getMessage());
            updateStatus(jobId, Status.FAILED, null, e.getMessage());
        }
    }

    public JobStatus getStatus(String jobId) {
        return jobStore.get(jobId);
    }

    private void updateStatus(String jobId, Status status, DocumentResult result, String error) {
        JobStatus current = jobStore.get(jobId);
        jobStore.put(jobId, JobStatus.builder()
            .jobId(jobId)
            .status(status)
            .fileName(current.getFileName())
            .result(result)
            .errorMessage(error)
            .build());
    }

    private String resolveMimeType(String filename) {
        if (filename == null) return "application/octet-stream";
        if (filename.endsWith(".pdf")) return "application/pdf";
        if (filename.endsWith(".png")) return "image/png";
        if (filename.endsWith(".jpg") || filename.endsWith(".jpeg")) return "image/jpeg";
        return "application/octet-stream";
    }
}
