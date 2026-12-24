package com.smarturl.url;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

class ShortCodeGeneratorTest {
    private final ShortCodeGenerator generator = new ShortCodeGenerator();

    @Test
    void generatedCodesAreEightBase62Characters() {
        Pattern base62 = Pattern.compile("[0-9A-Za-z]{8}");

        for (int attempt = 0; attempt < 100; attempt++) {
            String code = generator.generate();
            assertEquals(8, code.length());
            assertTrue(base62.matcher(code).matches());
        }
    }
}
