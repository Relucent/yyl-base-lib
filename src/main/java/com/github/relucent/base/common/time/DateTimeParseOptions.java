package com.github.relucent.base.common.time;

import java.time.ZoneId;
import java.util.Objects;

/**
 * 日期时间解析配置项<br>
 * 不可变对象，通过 {@code withXxx} 方法调整配置并返回新的配置项。<br>
 * 默认配置 {@link #DEFAULT} 按常规约定推断：<br>
 * 1. 纯数字文本 10 位视为 Unix 秒、13 位视为 Unix 毫秒<br>
 * 2. 两位年份映射到 2000-2099<br>
 * 3. 斜杠或短横线分隔的数字日期按美式「月/日/年」解释<br>
 * 4. 文本不带时区时使用 {@link ZoneUtil#getDefaultZoneId()} 默认时区
 */
public final class DateTimeParseOptions {

    // ==============================Fields=========================================
    /** 默认配置 */
    public static final DateTimeParseOptions DEFAULT = new DateTimeParseOptions(//
            TimestampMode.AUTO, //
            TwoDigitYearMode.PIVOT_2000, //
            DateOrder.MONTH_DAY, //
            null);

    /** 纯数字时间戳的识别方式 */
    private final TimestampMode timestampMode;
    /** 两位年份的解析方式 */
    private final TwoDigitYearMode twoDigitYearMode;
    /** 数字日期「月/日」顺序的解释方式 */
    private final DateOrder dateOrder;
    /** 默认时区ID（为null时使用系统默认时区） */
    private final ZoneId defaultZoneId;

    // ==============================Constructors===================================
    /**
     * 构造函数
     * @param timestampMode   纯数字时间戳的识别方式
     * @param twoDigitYearMode 两位年份的解析方式
     * @param dateOrder       数字日期「月/日」顺序的解释方式
     * @param defaultZoneId   默认时区ID
     */
    private DateTimeParseOptions(TimestampMode timestampMode, TwoDigitYearMode twoDigitYearMode, //
            DateOrder dateOrder, ZoneId defaultZoneId) {
        this.timestampMode = timestampMode;
        this.twoDigitYearMode = twoDigitYearMode;
        this.dateOrder = dateOrder;
        this.defaultZoneId = defaultZoneId;
    }

    // ==============================Methods========================================
    /**
     * 设置纯数字时间戳的识别方式
     * @param timestampMode 时间戳识别方式
     * @return 新的配置项
     */
    public DateTimeParseOptions withTimestampMode(TimestampMode timestampMode) {
        Objects.requireNonNull(timestampMode, "timestampMode");
        return new DateTimeParseOptions(timestampMode, twoDigitYearMode, dateOrder, defaultZoneId);
    }

    /**
     * 设置两位年份的解析方式
     * @param twoDigitYearMode 两位年份解析方式
     * @return 新的配置项
     */
    public DateTimeParseOptions withTwoDigitYearMode(TwoDigitYearMode twoDigitYearMode) {
        Objects.requireNonNull(twoDigitYearMode, "twoDigitYearMode");
        return new DateTimeParseOptions(timestampMode, twoDigitYearMode, dateOrder, defaultZoneId);
    }

    /**
     * 设置数字日期「月/日」顺序的解释方式
     * @param dateOrder 月日顺序解释方式
     * @return 新的配置项
     */
    public DateTimeParseOptions withDateOrder(DateOrder dateOrder) {
        Objects.requireNonNull(dateOrder, "dateOrder");
        return new DateTimeParseOptions(timestampMode, twoDigitYearMode, dateOrder, defaultZoneId);
    }

    /**
     * 设置默认时区，用于解释文本中不含时区/偏移的日期时间
     * @param defaultZoneId 默认时区ID，为 {@code null} 时使用 {@link ZoneUtil#getDefaultZoneId()} 默认时区
     * @return 新的配置项
     */
    public DateTimeParseOptions withDefaultZoneId(ZoneId defaultZoneId) {
        return new DateTimeParseOptions(timestampMode, twoDigitYearMode, dateOrder, defaultZoneId);
    }

    /**
     * 获取纯数字时间戳的识别方式
     * @return 时间戳识别方式
     */
    public TimestampMode getTimestampMode() {
        return timestampMode;
    }

    /**
     * 获取两位年份的解析方式
     * @return 两位年份解析方式
     */
    public TwoDigitYearMode getTwoDigitYearMode() {
        return twoDigitYearMode;
    }

    /**
     * 获取数字日期「月/日」顺序的解释方式
     * @return 月日顺序解释方式
     */
    public DateOrder getDateOrder() {
        return dateOrder;
    }

    /**
     * 获取默认时区
     * @return 默认时区ID，未设置时为 {@code null}
     */
    public ZoneId getDefaultZoneId() {
        return defaultZoneId;
    }

    // ==============================InnerClasses===================================
    /**
     * 纯数字时间戳的识别方式
     */
    public enum TimestampMode {
        /** 按位数推断：10 位视为秒、13 位视为毫秒（默认） */
        AUTO,
        /** 仅 10 位数字视为 Unix 秒 */
        SECONDS,
        /** 仅 13 位数字视为 Unix 毫秒 */
        MILLIS,
        /** 不识别时间戳 */
        REJECT
    }

    /**
     * 两位年份的解析方式
     */
    public enum TwoDigitYearMode {
        /** 两位年份映射到 2000-2099（默认） */
        PIVOT_2000,
        /** 不识别两位年份 */
        REJECT
    }

    /**
     * 数字日期「月/日」顺序的解释方式，仅影响形如 {@code 11/14/2025} 的短横线或斜杠日期
     */
    public enum DateOrder {
        /** 月在前：M/d/yyyy（默认） */
        MONTH_DAY,
        /** 日在前：d/M/yyyy */
        DAY_MONTH,
        /** 仅接受能唯一确定顺序的输入，月日都合法时按歧义拒绝 */
        UNAMBIGUOUS
    }
}
