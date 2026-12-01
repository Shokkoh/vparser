package com.shokkoh.vparser;

final class Identifiers {

    private static final byte START = 1;
    private static final byte PART = 2;
    private static final byte[] ASCII = new byte[128];

    static {
        for (int c = 'a'; c <= 'z'; c++) {
            ASCII[c] = START | PART;
        }
        for (int c = 'A'; c <= 'Z'; c++) {
            ASCII[c] = START | PART;
        }
        for (int c = '0'; c <= '9'; c++) {
            ASCII[c] = PART;
        }
        ASCII['$'] = START | PART;
        ASCII['_'] = START | PART;
    }

    private Identifiers() {
    }

    static boolean isStart(int cp) {
        if (cp < 128) {
            return (ASCII[cp] & START) != 0;
        }
        return switch (Character.getType(cp)) {
            case Character.UPPERCASE_LETTER, Character.LOWERCASE_LETTER, Character.TITLECASE_LETTER,
                    Character.MODIFIER_LETTER, Character.OTHER_LETTER, Character.LETTER_NUMBER -> true;
            default -> false;
        };
    }

    static boolean isPart(int cp) {
        if (cp < 128) {
            return (ASCII[cp] & PART) != 0;
        }
        if (cp == 0x200C || cp == 0x200D) {
            return true;
        }
        return switch (Character.getType(cp)) {
            case Character.UPPERCASE_LETTER, Character.LOWERCASE_LETTER, Character.TITLECASE_LETTER,
                    Character.MODIFIER_LETTER, Character.OTHER_LETTER, Character.LETTER_NUMBER,
                    Character.NON_SPACING_MARK, Character.COMBINING_SPACING_MARK, Character.DECIMAL_DIGIT_NUMBER,
                    Character.CONNECTOR_PUNCTUATION -> true;
            default -> false;
        };
    }

    static boolean isIdentifierName(String text) {
        if (text.isEmpty()) {
            return false;
        }
        int cp = text.codePointAt(0);
        if (!isStart(cp)) {
            return false;
        }
        for (int i = Character.charCount(cp); i < text.length(); i += Character.charCount(cp)) {
            cp = text.codePointAt(i);
            if (!isPart(cp)) {
                return false;
            }
        }
        return true;
    }
}
