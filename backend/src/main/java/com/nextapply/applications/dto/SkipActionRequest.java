package com.nextapply.applications.dto;

import jakarta.validation.constraints.Size;

public record SkipActionRequest(@Size(max = 1000) String note) {
}
