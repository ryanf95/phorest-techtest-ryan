package com.fruitmachine.persistence;

import com.fruitmachine.domain.Colour;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Persists a machine's colour palette as a single JSON string-array column rather than
 * an {@code @ElementCollection} join table, avoiding hundreds or thousands of individual
 * INSERT/DELETE statements when reconfiguring large palettes.
 */
@Converter
public class ColourListConverter implements AttributeConverter<List<Colour>, String> {

    @Override
    public String convertToDatabaseColumn(List<Colour> colours) {
        if (colours == null) {
            return null;
        }
        StringBuilder sb = new StringBuilder(colours.size() * 12 + 2);
        sb.append('[');
        for (int i = 0; i < colours.size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            appendJsonString(sb, colours.get(i).value());
        }
        sb.append(']');
        return sb.toString();
    }

    @Override
    public List<Colour> convertToEntityAttribute(String dbData) {
        if (dbData == null) {
            return null;
        }
        String trimmed = dbData.trim();
        if (trimmed.length() < 2 || trimmed.charAt(0) != '[' || trimmed.charAt(trimmed.length() - 1) != ']') {
            throw new IllegalStateException("Malformed colours JSON array in database");
        }

        List<Colour> result = new ArrayList<>();
        int index = 1;
        int end = trimmed.length() - 1;

        while (index < end) {
            index = skipWhitespace(trimmed, index, end);
            if (index >= end) {
                break;
            }
            if (trimmed.charAt(index) != '"') {
                throw new IllegalStateException("Expected '\"' at index " + index + " in colours JSON");
            }
            index++; // consume opening quote
            StringBuilder value = new StringBuilder();
            boolean closed = false;
            while (index < end) {
                char c = trimmed.charAt(index++);
                if (c == '"') {
                    closed = true;
                    break;
                }
                if (c == '\\') {
                    if (index >= end) {
                        throw new IllegalStateException("Unterminated escape sequence in colours JSON");
                    }
                    char escaped = trimmed.charAt(index++);
                    switch (escaped) {
                        case '"', '\\', '/' -> value.append(escaped);
                        case 'b' -> value.append('\b');
                        case 'f' -> value.append('\f');
                        case 'n' -> value.append('\n');
                        case 'r' -> value.append('\r');
                        case 't' -> value.append('\t');
                        case 'u' -> {
                            if (index + 4 > end) {
                                throw new IllegalStateException("Invalid unicode escape in colours JSON");
                            }
                            String hex = trimmed.substring(index, index + 4);
                            value.append((char) Integer.parseInt(hex, 16));
                            index += 4;
                        }
                        default -> throw new IllegalStateException("Invalid escape '\\" + escaped + "' in colours JSON");
                    }
                } else {
                    value.append(c);
                }
            }
            if (!closed) {
                throw new IllegalStateException("Unterminated string in colours JSON");
            }
            result.add(new Colour(value.toString()));

            index = skipWhitespace(trimmed, index, end);
            if (index < end) {
                if (trimmed.charAt(index) != ',') {
                    throw new IllegalStateException("Expected ',' at index " + index + " in colours JSON");
                }
                index = skipWhitespace(trimmed, index + 1, end);
                if (index >= end) {
                    throw new IllegalStateException("Trailing comma in colours JSON");
                }
            }
        }
        return Collections.unmodifiableList(result);
    }

    private static int skipWhitespace(String s, int index, int end) {
        while (index < end && Character.isWhitespace(s.charAt(index))) {
            index++;
        }
        return index;
    }

    private static void appendJsonString(StringBuilder sb, String value) {
        sb.append('"');
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\b' -> sb.append("\\b");
                case '\f' -> sb.append("\\f");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        sb.append('"');
    }
}
