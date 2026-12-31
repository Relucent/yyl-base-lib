package com.github.relucent.base.common.time;

import java.time.DateTimeException;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.Month;
import java.time.MonthDay;
import java.time.ZonedDateTime;
import java.time.chrono.Era;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoField;
import java.time.temporal.TemporalAccessor;
import java.time.temporal.TemporalField;
import java.time.temporal.UnsupportedTemporalTypeException;

import com.github.relucent.base.common.lang.StringUtil;

/**
 * {@link TemporalAccessor} 工具类
 */
public class TemporalAccessorUtil {

    // =================================Fields=================================================

    // =================================Constructors===========================================
    /**
     * 工具类方法，实例不应在标准编程中构造。
     */
    protected TemporalAccessorUtil() {

    }

    // =================================Methods================================================
    /**
     * 安全获取时间的某个属性，属性不存在返回默认值
     * @param temporal 时间对象
     * @param field    需要获取的属性
     * @return 时间的值，如果无法获取则默认值
     */
    public static int get(TemporalAccessor temporal, TemporalField field) {
        if (temporal.isSupported(field)) {
            return temporal.get(field);
        }
        return (int) field.range().getMinimum();
    }

    /**
     * {@link TemporalAccessor}转换为 时间戳（从1970-01-01T00:00:00Z开始的毫秒数）<br>
     * 如果为{@link Month}，调用{@link Month#getValue()}
     * @param temporal 时间对象
     * @return {@link Instant}对象
     */
    public static long toEpochMilli(TemporalAccessor temporal) {
        if (temporal instanceof Month) {
            return ((Month) temporal).getValue();
        }
        return toInstant(temporal).toEpochMilli();
    }

    /**
     * 将{@link TemporalAccessor}转换为 {@link LocalDateTime}对象。<br>
     * 时区与缺失项的处理规则见 {@link DateTimeParser}。
     * @param temporal 时间对象
     * @return 日期时间对象{@code LocalDateTime}
     * @see DateTimeParser
     */
    public static LocalDateTime toLocalDateTime(TemporalAccessor temporal) {
        if (temporal == null) {
            return null;
        }
        return toZonedDateTime(temporal).toLocalDateTime();
    }

    /**
     * 将{@link TemporalAccessor}转换为 {@link ZonedDateTime}对象。<br>
     * 可以处理一些 {@code ZonedDateTime.from(TemporalAccessor)}不能返回结果的情况。<br>
     * @param temporal 时间对象
     * @return 带时区的日期时间对象{@code ZonedDateTime}
     * @see ZonedDateTime#from(TemporalAccessor)
     */
    public static ZonedDateTime toZonedDateTime(TemporalAccessor temporal) {
        if (temporal == null) {
            return null;
        }
        return DateTimeParser.toZonedDateTime(temporal, ZoneUtil.getDefaultZoneId());
    }

    /**
     * {@link TemporalAccessor}转换为 {@link Instant}对象<br>
     * 此方法会最大限度进行转化处理，尽量不抛出发异常：<br>
     * 如果入参为空，则会直接返回null。<br>
     * 如果TemporalAccessor缺失时区信息，则会使用默认的时区。<br>
     * 如果TemporalAccessor缺失日期信息，则会补偿默认的日期“1970-01-01”。<br>
     * 如果TemporalAccessor缺失时间信息，则会补偿默认的时间“00:00:00”。<br>
     * 但是如果所有关键信息都缺失，则会抛出 {@link DateTimeException} 异常<br>
     * @param temporal 时间对象
     * @return {@link Instant}对象
     */
    public static Instant toInstant(TemporalAccessor temporal) {
        if (temporal == null) {
            return null;
        }
        if (temporal instanceof Instant) {
            return (Instant) temporal;
        }
        return DateTimeParser.toZonedDateTime(temporal, ZoneUtil.getDefaultZoneId()).toInstant();
    }

    /** 从 {@link TemporalAccessor} 提取日期，缺失的月/日按最小值（1）补全 */
    static LocalDate toLocalDate(TemporalAccessor temporal) {
        return LocalDate.of(//
                get(temporal, ChronoField.YEAR), //
                get(temporal, ChronoField.MONTH_OF_YEAR), //
                get(temporal, ChronoField.DAY_OF_MONTH)//
        );
    }

    /** 从 {@link TemporalAccessor} 提取时间，缺失的分/秒/纳秒按最小值（0）补全 */
    static LocalTime toLocalTime(TemporalAccessor temporal) {
        return LocalTime.of(//
                get(temporal, ChronoField.HOUR_OF_DAY), //
                get(temporal, ChronoField.MINUTE_OF_HOUR), //
                get(temporal, ChronoField.SECOND_OF_MINUTE), //
                get(temporal, ChronoField.NANO_OF_SECOND)//
        );
    }

    /**
     * 格式化日期时间为指定格式<br>
     * 如果为{@link Month}，调用{@link Month#toString()}
     * @param temporal  {@link TemporalAccessor}
     * @param formatter 日期格式化器，预定义的格式见：{@link DateTimeFormatter}
     * @return 格式化后的字符串
     */
    public static String format(TemporalAccessor temporal, DateTimeFormatter formatter) {

        if (temporal == null) {
            return null;
        }

        if (temporal instanceof DayOfWeek || temporal instanceof Month || temporal instanceof Era
                || temporal instanceof MonthDay) {
            return temporal.toString();
        }

        if (formatter == null) {
            formatter = DateTimeFormatter.ISO_LOCAL_DATE_TIME;
        }

        try {
            return formatter.format(temporal);
        } catch (UnsupportedTemporalTypeException e) {
            if (temporal instanceof LocalDate && e.getMessage().contains("HourOfDay")) {
                // 用户传入LocalDate，但是要求格式化带有时间部分，转换为LocalDateTime重试
                return formatter.format(((LocalDate) temporal).atStartOfDay());
            } else if (temporal instanceof LocalTime && e.getMessage().contains("YearOfEra")) {
                // 用户传入LocalTime，但是要求格式化带有日期部分，转换为LocalDateTime重试
                return formatter.format(((LocalTime) temporal).atDate(LocalDate.now()));
            } else if (temporal instanceof Instant) {
                // 时间戳没有时区信息，赋予默认时区
                return formatter.format(((Instant) temporal).atZone(ZoneUtil.getDefaultZoneId()));
            }
            throw e;
        }
    }

    /**
     * 使用指定的 时间格式解析时间格式字符串
     * @param text    时间文本
     * @param pattern 时间格式
     * @return 时间对象{@code TemporalAccessor}
     */
    public static final TemporalAccessor parse(String text, String pattern) {
        return StringUtil.isEmpty(text) ? null : DateTimeFormatter.ofPattern(pattern).parse(text);
    }

    /**
     * 使用指定的格式化器解析时间格式字符串
     * @param text      时间文本
     * @param formatter 时间格式化器
     * @return 时间对象{@code TemporalAccessor}
     */
    public static final TemporalAccessor parse(String text, DateTimeFormatter formatter) {
        return StringUtil.isEmpty(text) ? null : formatter.parse(text);
    }

    /**
     * 解析日期格式字符串<br>
     * 支持的输入格式见 {@link DateTimeParser#parse(String)}。<br>
     * 本方法返回原始时间对象，不补默认时区，时区由下游按 {@link ZoneUtil#getDefaultZoneId()} 补齐。
     * @param text 时间文本
     * @return 时间对象{@code TemporalAccessor}，无法解析时返回 {@code null}
     * @see DateTimeParser#parse(String)
     */
    public static TemporalAccessor parse(String text) {
        return DateTimeParser.parseRaw(text);
    }
}
