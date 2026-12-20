package com.cst3492.ticket.ai;

import java.io.IOException;

@FunctionalInterface
interface AiProvider {
    AiAssessment assess(String title, String description) throws IOException, InterruptedException;
}
