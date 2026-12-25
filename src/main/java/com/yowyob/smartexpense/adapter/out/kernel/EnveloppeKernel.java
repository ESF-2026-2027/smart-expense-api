package com.yowyob.smartexpense.adapter.out.kernel;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Forme commune des réponses du Kernel : {@code {success, data, message, errorCode, timestamp}}.
 * {@link AppelKernel} la retire et ne rend que {@code data}.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record EnveloppeKernel<T>(Boolean success, T data, String message, String errorCode) {
}
