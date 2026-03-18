package org.hartford.geminidocaidemo.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class JobStatus {
    public enum Status { PENDING, PROCESSING, COMPLETED, FAILED }

    private String jobId;
    private Status status;
    private String fileName;
    private DocumentResult result;
    private String errorMessage;
}
