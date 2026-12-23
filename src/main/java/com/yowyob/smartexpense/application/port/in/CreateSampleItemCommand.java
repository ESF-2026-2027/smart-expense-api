package com.yowyob.smartexpense.application.port.in;

import java.util.UUID;

public record CreateSampleItemCommand(UUID tenantId, String name) {
}

