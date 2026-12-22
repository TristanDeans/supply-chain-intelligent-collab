package org.td.util;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 统一返回体：{success, message, code, resultObj}。
 * Controller 一律返回该结构，前端按 success 判断，按 resultObj 取数据。
 */
@Data
public class AjaxResult<T> {

    @Schema(description = "操作是否成功")
    private Boolean success = true;

    @Schema(description = "提示信息", example = "操作成功")
    private String message = "操作成功";

    @Schema(description = "状态码，200 表示成功", example = "200")
    private Integer code = 200;

    @Schema(description = "返回数据")
    private T resultObj;

    public static <T> AjaxResult<T> success() {
        return new AjaxResult<>();
    }

    public static <T> AjaxResult<T> success(T data) {
        AjaxResult<T> result = new AjaxResult<>();
        result.setResultObj(data);
        return result;
    }

    public static <T> AjaxResult<T> success(String message, T data) {
        AjaxResult<T> result = new AjaxResult<>();
        result.setMessage(message);
        result.setResultObj(data);
        return result;
    }

    public static <T> AjaxResult<T> error(String message) {
        AjaxResult<T> result = new AjaxResult<>();
        result.setSuccess(false);
        result.setCode(500);
        result.setMessage(message);
        return result;
    }

    public static <T> AjaxResult<T> error(Integer code, String message) {
        AjaxResult<T> result = new AjaxResult<>();
        result.setSuccess(false);
        result.setCode(code);
        result.setMessage(message);
        return result;
    }
}
