package org.hartford.geminidocaidemo.util;

import org.hartford.geminidocaidemo.model.DocumentResult;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

public class ValidationUtil {

    public static List<String> validate(DocumentResult result) {
        List<String> errors = new ArrayList<>();

        if (result.getName() == null || result.getName().isBlank())
            errors.add("Missing required field: name");

        if (result.getPolicyNumber() == null || result.getPolicyNumber().isBlank())
            errors.add("Missing required field: policyNumber");

        if (result.getDate() == null || result.getDate().isBlank()) {
            errors.add("Missing required field: date");
        } else {
            try {
                LocalDate.parse(result.getDate());
            } catch (DateTimeParseException e) {
                errors.add("Invalid date format (expected yyyy-MM-dd): " + result.getDate());
            }
        }

        return errors;
    }
}
