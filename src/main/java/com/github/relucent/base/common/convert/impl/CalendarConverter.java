package com.github.relucent.base.common.convert.impl;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeParseException;
import java.time.temporal.TemporalAccessor;
import java.util.Calendar;
import java.util.Date;
import java.util.TimeZone;

import com.github.relucent.base.common.convert.BasicConverter;
import com.github.relucent.base.common.reflect.TypeReference;
import com.github.relucent.base.common.reflect.TypeReferenceCache;
import com.github.relucent.base.common.reflect.internal.ObjectConstructor;
import com.github.relucent.base.common.reflect.internal.ObjectConstructorCache;
import com.github.relucent.base.common.time.DateTimeParser;
import com.github.relucent.base.common.time.TemporalAccessorUtil;
import com.github.relucent.base.common.time.ZoneUtil;

/**
 * 日历类型转换器<br>
 * 源对象自带时区或偏移时保留该时区，否则使用 {@link ZoneUtil#getDefaultZoneId()} 默认时区。
 */
public class CalendarConverter implements BasicConverter<Calendar> {

    public static final CalendarConverter INSTANCE = new CalendarConverter();

    @Override
    public Calendar convertInternal(Object source, Class<? extends Calendar> toType) {
        ZonedDateTime zonedDateTime = resolveZonedDateTime(source);
        Date date;
        ZoneId zoneId;
        if (zonedDateTime != null) {
            date = Date.from(zonedDateTime.toInstant());
            zoneId = zonedDateTime.getZone();
        } else {
            date = DateConverter.INSTANCE.convert(source, Date.class);
            if (date == null) {
                return null;
            }
            zoneId = resolveZoneId(source);
        }

        TimeZone timeZone = TimeZone.getTimeZone(zoneId);
        if (Calendar.class.equals(toType)) {
            Calendar calendar = Calendar.getInstance(timeZone);
            calendar.setTime(date);
            return calendar;
        }

        TypeReference<? extends Calendar> typeReference = TypeReferenceCache.INSTANCE.get(toType);
        ObjectConstructor<? extends Calendar> constructor = ObjectConstructorCache.INSTANCE.get(typeReference);
        Calendar calendar = constructor.construct();
        calendar.setTimeZone(timeZone);
        calendar.setTime(date);
        return calendar;
    }

    /** 将自带时区信息的源对象解析为带时区的日期时间，无时区信息时返回 {@code null} */
    private static ZonedDateTime resolveZonedDateTime(Object source) {
        if (source instanceof ZonedDateTime) {
            return (ZonedDateTime) source;
        }
        if (source instanceof OffsetDateTime) {
            return ((OffsetDateTime) source).toZonedDateTime();
        }
        if (source instanceof TemporalAccessor) {
            try {
                return TemporalAccessorUtil.toZonedDateTime((TemporalAccessor) source);
            } catch (RuntimeException ignore) {
                // 字段不足的 TemporalAccessor 交由 DateConverter 按时间戳处理
                return null;
            }
        }
        if (source instanceof CharSequence) {
            try {
                return DateTimeParser.parse(source.toString());
            } catch (DateTimeParseException ignore) {
                // 非日期文本（如 new Date(...) 模式）交由 DateConverter 处理
                return null;
            }
        }
        return null;
    }

    /** 无时区的源对象：Calendar 沿用原时区，其余使用默认时区 */
    private static ZoneId resolveZoneId(Object source) {
        if (source instanceof Calendar) {
            return ((Calendar) source).getTimeZone().toZoneId();
        }
        return ZoneUtil.getDefaultZoneId();
    }
}
