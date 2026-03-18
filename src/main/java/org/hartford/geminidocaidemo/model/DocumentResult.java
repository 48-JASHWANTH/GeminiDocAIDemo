package org.hartford.geminidocaidemo.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class DocumentResult {
    private String name;
    private String policyNumber;
    private String date;
    private Double confidence;
    private String documentType;
    private String error;
}
