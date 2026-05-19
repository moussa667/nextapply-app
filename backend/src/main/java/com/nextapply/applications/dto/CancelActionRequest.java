package com.nextapply.applications.dto;

import jakarta.validation.constraints.Size;

public record CancelActionRequest(@Size(max = 1000) String note) {
}
