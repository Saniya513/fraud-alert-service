package io.github.saniya513.fraudalert.service;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

public class TransferNotFoundException extends ErrorResponseException {

    public TransferNotFoundException(UUID transferId) {
        super(HttpStatus.NOT_FOUND, problem(transferId), null);
    }

    private static ProblemDetail problem(UUID transferId) {
        var p = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, "No fraud check for transfer " + transferId);
        p.setTitle("Transfer not found");
        return p;
    }
}
