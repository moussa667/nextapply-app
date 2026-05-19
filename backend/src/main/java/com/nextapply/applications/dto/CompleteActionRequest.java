package com.nextapply.applications.dto;

import jakarta.validation.constraints.Size;

public record CompleteActionRequest(@Size(max = 1000) String note) {
}
