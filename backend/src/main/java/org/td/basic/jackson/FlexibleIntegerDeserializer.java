package org.td.basic.jackson;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.exc.InvalidFormatException;

import java.io.IOException;
import java.math.BigDecimal;

/** 兼容「7」「7天」「7日」这类整数天数的写法，统一转换成 Integer。 */
public class FlexibleIntegerDeserializer extends JsonDeserializer<Integer> {

    @Override
    public Integer deserialize(JsonParser parser, DeserializationContext context) throws IOException {
        JsonToken token = parser.currentToken();
        if (token == JsonToken.VALUE_NULL) {
            return null;
        }
        if (token == JsonToken.VALUE_NUMBER_INT) {
            return parser.getIntValue();
        }
        String raw = parser.getText();
        if (raw == null || raw.trim().isEmpty()) {
            return null;
        }
        String text = raw.trim().replace(",", "").replace("，", "").replaceAll("\\s+", "");
        text = text.replaceFirst("[天日]$", "");
        if (!text.matches("\\d+")) {
            throw InvalidFormatException.from(parser, "整数格式不正确，例如 7 或 7天", raw, Integer.class);
        }
        try {
            return new BigDecimal(text).intValueExact();
        } catch (ArithmeticException | NumberFormatException e) {
            throw InvalidFormatException.from(parser, "整数超出范围", raw, Integer.class);
        }
    }
}
