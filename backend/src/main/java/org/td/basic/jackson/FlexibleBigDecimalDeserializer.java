package org.td.basic.jackson;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.exc.InvalidFormatException;

import java.io.IOException;
import java.math.BigDecimal;

/**
 * 兼容供应商注册时常见的金额/数量写法：纯数字、数字字符串、千分位逗号、￥/元后缀，以及「2万」「1.5w」这类缩写。
 * 落库前统一转换为 BigDecimal 数值，避免把 "2万" 直接交给 Jackson 默认解析器报英文反序列化异常。
 */
public class FlexibleBigDecimalDeserializer extends JsonDeserializer<BigDecimal> {

    private static final BigDecimal TEN_THOUSAND = new BigDecimal("10000");

    @Override
    public BigDecimal deserialize(JsonParser parser, DeserializationContext context) throws IOException {
        JsonToken token = parser.currentToken();
        if (token == JsonToken.VALUE_NULL) {
            return null;
        }
        if (token == JsonToken.VALUE_NUMBER_INT || token == JsonToken.VALUE_NUMBER_FLOAT) {
            return parser.getDecimalValue();
        }
        if (token != JsonToken.VALUE_STRING) {
            throw InvalidFormatException.from(parser, "数字格式不正确", parser.getText(), BigDecimal.class);
        }
        String raw = parser.getText();
        if (raw == null || raw.trim().isEmpty()) {
            return null;
        }
        String text = raw.trim().replace(",", "").replace("，", "").replaceAll("\\s+", "");
        text = text.replaceFirst("^[¥￥]", "");
        text = text.replaceFirst("人民币$", "").replaceFirst("元$", "");
        BigDecimal multiplier = BigDecimal.ONE;
        if (text.endsWith("万") || text.endsWith("w") || text.endsWith("W")) {
            multiplier = TEN_THOUSAND;
            text = text.substring(0, text.length() - 1);
        }
        if (!text.matches("\\d+(\\.\\d+)?")) {
            throw InvalidFormatException.from(parser, "数字格式不正确，可填写如 20000 或 2万", raw, BigDecimal.class);
        }
        return new BigDecimal(text).multiply(multiplier);
    }
}
