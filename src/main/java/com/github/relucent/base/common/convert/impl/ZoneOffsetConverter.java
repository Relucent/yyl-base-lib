package com.github.relucent.base.common.convert.impl;

import java.time.OffsetDateTime;
import java.time.OffsetTime;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;

import com.github.relucent.base.common.convert.BasicConverter;
import com.github.relucent.base.common.lang.StringUtil;

/**
 * {@code ZoneOffset}转换器<br>
 * 支持偏移量对象、带偏移的时间对象以及偏移量文本（如 {@code +08:00}、{@code +0800}、{@code Z}）。<br>
 * 区域时区（如 {@code Asia/Shanghai}）不存在固定偏移量，按转换失败处理。
 */
public class ZoneOffsetConverter implements BasicConverter<ZoneOffset> {

    public static final ZoneOffsetConverter INSTANCE = new ZoneOffsetConverter();

    public ZoneOffset convertInternal(Object source, Class<? extends ZoneOffset> toType) {
        if (source instanceof ZoneOffset) {
            return (ZoneOffset) source;
        }
        if (source instanceof ZonedDateTime) {
            return ((ZonedDateTime) source).getOffset();
        }
        if (source instanceof OffsetDateTime) {
            return ((OffsetDateTime) source).getOffset();
        }
        if (source instanceof OffsetTime) {
            return ((OffsetTime) source).getOffset();
        }
        try {
            return ZoneOffset.of(StringUtil.string(source));
        } catch (Exception ignore) {
            // 非偏移量文本（含区域时区 ID）按转换失败处理
            return null;
        }
    }
}
