package com.github.relucent.base.common.time;

import java.time.DateTimeException;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.Month;
import java.time.MonthDay;
import java.time.OffsetDateTime;
import java.time.OffsetTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.chrono.Era;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.DateTimeParseException;
import java.time.format.SignStyle;
import java.time.format.TextStyle;
import java.time.temporal.ChronoField;
import java.time.temporal.TemporalAccessor;
import java.time.temporal.TemporalField;
import java.time.temporal.TemporalQueries;
import java.time.temporal.UnsupportedTemporalTypeException;
import java.util.Locale;

import com.github.relucent.base.common.lang.StringUtil;
import com.github.relucent.base.common.logging.Logger;

/**
 * {@link TemporalAccessor} 工具类
 */
public class TemporalAccessorUtil {

    // =================================Fields=================================================
    /** 日志器 */
    private static final Logger LOGGER = Logger.getLogger(TemporalAccessorUtil.class);

    /** 默认初始日期（Unix Epoch 时间零点） */
    private static final LocalDate DEFAULT_EPOCH_DATE = LocalDate.of(1970, 1, 1);

    /**
     * 常用的时间解析器列表<br>
     */
    private static final DateTimeFormatter[] DATE_TIME_FORMATTERS = { //
            // 1. ISO 标准格式（尽量放前面，严格匹配）
            DateTimeFormatter.ISO_ZONED_DATE_TIME, // 2025-11-14T17:00:00+08:00[Asia/Shanghai]
            DateTimeFormatter.ISO_OFFSET_DATE_TIME, // 2025-11-14T17:00:00+08:00
            DateTimeFormatter.ISO_LOCAL_DATE_TIME, // 2025-11-14T17:00:00
            DateTimeFormatter.ISO_INSTANT, // 2025-11-14T09:00:00Z
            DateTimeFormatter.ISO_OFFSET_DATE, // 2025-11-14+08:00
            DateTimeFormatter.ISO_OFFSET_TIME, // 17:00:00+08:00
            DateTimeFormatter.ISO_LOCAL_DATE, // 2025-11-14
            DateTimeFormatter.ISO_LOCAL_TIME, // 17:00:00
            DateTimeFormatter.ISO_ORDINAL_DATE, // 2025-318
            DateTimeFormatter.RFC_1123_DATE_TIME, // Fri, 14 Nov 2025 17:00:00 GMT

            // 2. 自定义常用格式（用户输入）
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS"), // 含毫秒(点分隔)
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"), // 含时分秒
            DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm:ss"), // 斜杠分隔
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"), // 少秒
            DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm"), //
            DateTimeFormatter.ofPattern("yyyy-MM-dd"), // 只有日期
            DateTimeFormatter.ofPattern("yyyy/MM/dd"), // 斜杠日期
            DateTimeFormatter.ofPattern("MM/dd/yyyy"), // 美式 月/日/年
            DateTimeFormatter.ofPattern("yyyy'年'MM'月'dd'日'"), // 中文日期
            DateTimeFormatter.ofPattern("HH:mm:ss,SSS"), // 逗号分隔小数秒
            DateTimeFormatter.ofPattern("hh:mm a", Locale.ENGLISH), // 12 小时制带 AM/PM(英文)

            // 3. 紧凑数字型日期时间
            DateTimeFormatter.ofPattern("yyyyMMddHHmmss"), // 紧凑型日期时间
            DateTimeFormatter.ofPattern("yyyy-MM"), // 仅年月
            DateTimeFormatter.BASIC_ISO_DATE, // yyyyMMdd

            // 4. 英文文本型日期（与 DateUtil 保持一致）
            DateTimeFormatter.ofPattern("d MMM yyyy h:m a", Locale.ENGLISH), // 30 Jun 2017 2:40 PM
            DateTimeFormatter.ofPattern("MMM d, yyyy HH:mm", Locale.ENGLISH), // Jun 30, 2017 14:30
            DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.ENGLISH), // Jun 30, 2017
            DateTimeFormatter.ofPattern("EEE MMM dd HH:mm:ss zzz yyyy", Locale.ENGLISH) // Date#toString
    };

    /** 日期分隔符候选（下标即分流索引） */
    private static final char[] DATE_SEPARATORS = { '-', '/', '.' };
    /** 按「分隔符 × 年份宽度(1-4)」预建的 y-M-d 专用解析器 */
    private static final DateTimeFormatter[][] YMD_FORMATTERS = new DateTimeFormatter[3][4];
    /** 按「分隔符 × 年份宽度(1-4)」预建的 y-M 专用解析器 */
    private static final DateTimeFormatter[][] YM_FORMATTERS = new DateTimeFormatter[3][4];
    /** 按年份宽度(1-4)预建的中文日期专用解析器 */
    private static final DateTimeFormatter[] CHINESE_FORMATTERS = new DateTimeFormatter[4];
    /** 美式 M/d/yyyy 专用解析器（下标 0='/'、1='-'） */
    private static final DateTimeFormatter[] US_MDY_FORMATTERS = new DateTimeFormatter[2];
    /** 纯时间（含 AM/PM、偏移、时区）快速解析器 */
    private static final DateTimeFormatter FLEXIBLE_TIME = createTimeFormatter();
    /** 紧凑数字格式的字段顺序与固定宽度 */
    private static final ChronoField[] COMPACT_FIELDS = { ChronoField.YEAR, ChronoField.MONTH_OF_YEAR, //
            ChronoField.DAY_OF_MONTH, ChronoField.HOUR_OF_DAY, ChronoField.MINUTE_OF_HOUR,
            ChronoField.SECOND_OF_MINUTE };
    private static final int[] COMPACT_WIDTHS = { 4, 2, 2, 2, 2, 2 };
    /** 纯数字紧凑格式，按数字长度索引（4/6/8/12/14/17 位） */
    private static final DateTimeFormatter[] COMPACT_FORMATTERS = createCompactFormatters();

    static {
        for (int s = 0; s < DATE_SEPARATORS.length; s++) {
            for (int y = 1; y <= 4; y++) {
                YMD_FORMATTERS[s][y - 1] = createYmdFormatter(DATE_SEPARATORS[s], y);
                YM_FORMATTERS[s][y - 1] = createYmFormatter(DATE_SEPARATORS[s], y);
            }
        }
        for (int y = 1; y <= 4; y++) {
            CHINESE_FORMATTERS[y - 1] = createChineseFormatter(y);
        }
        US_MDY_FORMATTERS[0] = createUsMdyFormatter('/');
        US_MDY_FORMATTERS[1] = createUsMdyFormatter('-');
    }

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
     * 可以处理一些 {@code LocalDateTime.from(TemporalAccessor)}不能返回结果的情况。<br>
     * @param temporal 时间对象
     * @return 日期时间对象{@code LocalDateTime}
     * @see LocalDateTime#from(TemporalAccessor)
     */
    public static LocalDateTime toLocalDateTime(TemporalAccessor temporal) {
        if (temporal == null) {
            return null;
        }

        if (temporal instanceof Instant) {
            return LocalDateTime.ofInstant((Instant) temporal, ZoneUtil.getDefaultZoneId());
        }

        if (temporal instanceof LocalDate) {
            return ((LocalDate) temporal).atStartOfDay();
        }

        try {
            return LocalDateTime.from(temporal);
        } catch (DateTimeException e) {
            // ignore
        }

        try {
            return ZonedDateTime.from(temporal).toLocalDateTime();
        } catch (final Exception ignore) {
            // ignore
        }

        try {
            return LocalDateTime.ofInstant(Instant.from(temporal), ZoneUtil.getDefaultZoneId());
        } catch (DateTimeException e) {
            // ignore
        }

        return LocalDateTime.of(//
                get(temporal, ChronoField.YEAR), // 年
                get(temporal, ChronoField.MONTH_OF_YEAR), // 月
                get(temporal, ChronoField.DAY_OF_MONTH), // 日
                get(temporal, ChronoField.HOUR_OF_DAY), // 时
                get(temporal, ChronoField.MINUTE_OF_HOUR), // 分
                get(temporal, ChronoField.SECOND_OF_MINUTE), // 秒
                get(temporal, ChronoField.NANO_OF_SECOND)// 纳秒
        );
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

        if (temporal instanceof Instant) {
            return ZonedDateTime.ofInstant((Instant) temporal, ZoneUtil.getDefaultZoneId());
        }
        if (temporal instanceof LocalDateTime) {
            return ((LocalDateTime) temporal).atZone(ZoneUtil.getDefaultZoneId());
        }

        try {
            return ZonedDateTime.from(temporal);
        } catch (DateTimeException e) {
            // ignore
        }
        try {
            return ZonedDateTime.ofInstant(Instant.from(temporal), ZoneUtil.getDefaultZoneId());
        } catch (DateTimeException e2) {
            // ignore
        }

        return ZonedDateTime.of(//
                get(temporal, ChronoField.YEAR), // 年
                get(temporal, ChronoField.MONTH_OF_YEAR), // 月
                get(temporal, ChronoField.DAY_OF_MONTH), // 日
                get(temporal, ChronoField.HOUR_OF_DAY), // 时
                get(temporal, ChronoField.MINUTE_OF_HOUR), // 分
                get(temporal, ChronoField.SECOND_OF_MINUTE), // 秒
                get(temporal, ChronoField.NANO_OF_SECOND), // 纳秒
                ZoneUtil.getDefaultZoneId() // 时区
        );
    }

    /**
     * {@link TemporalAccessor}转换为 {@link Instant}对象<br>
     * 此方法会最大限度进行转化处理，尽量不抛出发异常：<br>
     * 如果入参为空，则会直接返回null。<br>
     * 如果TemporalAccessor缺失时区信息，则会使用默认的时区。<br>
     * 如果TemporalAccessor缺失日期信息，则会补偿默认的日期“1970-01-01”。<br>
     * 如果TemporalAccessor缺失时间信息，则会补偿默认的时间“00:00:00”。<br>
     * 但是如果所有关键信息都缺失，则会抛出 DateTimeException 异常<br>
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
        if (temporal instanceof LocalDateTime) {
            return ((LocalDateTime) temporal).atZone(ZoneUtil.getDefaultZoneId()).toInstant();
        }
        if (temporal instanceof ZonedDateTime) {
            return ((ZonedDateTime) temporal).toInstant();
        }
        if (temporal instanceof OffsetDateTime) {
            return ((OffsetDateTime) temporal).toInstant();
        }
        if (temporal instanceof LocalDate) {
            return ((LocalDate) temporal).atStartOfDay(ZoneUtil.getDefaultZoneId()).toInstant();
        }
        if (temporal instanceof LocalTime) {
            // 指定本地时间转换 为Instant，取当天日期
            return ((LocalTime) temporal).atDate(LocalDate.now()).atZone(ZoneUtil.getDefaultZoneId()).toInstant();
        }
        if (temporal instanceof OffsetTime) {
            // 指定本地时间转换 为Instant，取当天日期
            return ((OffsetTime) temporal).atDate(LocalDate.now()).toInstant();
        }
        // Instant
        try {
            return Instant.from(temporal);
        } catch (Exception e) {
            ZoneId defaultZone = ZoneUtil.getDefaultZoneId();
            // 文本自带时区区域（如 [Asia/Shanghai]）时优先采用，否则用默认时区
            ZoneId parsedZone = temporal.query(TemporalQueries.zoneId());
            ZoneId effectiveZone = parsedZone != null ? parsedZone : defaultZone;
            // 包含年份（月/日缺失时按 1 补全，兼容 yyyy、yyyyMM 等不完整日期）
            boolean hasYear = temporal.isSupported(ChronoField.YEAR);
            // 包含时间部分
            boolean hasTime = temporal.isSupported(ChronoField.HOUR_OF_DAY)//
                    && temporal.isSupported(ChronoField.MINUTE_OF_HOUR);
            // 包含时间偏移部分
            boolean hasOffset = temporal.isSupported(ChronoField.OFFSET_SECONDS);

            // 包含：日期、时间、偏移
            if (hasYear && hasTime && hasOffset) {
                ZoneOffset offset = ZoneOffset.ofTotalSeconds(get(temporal, ChronoField.OFFSET_SECONDS));
                return LocalDateTime.of(toLocalDate(temporal), toLocalTime(temporal)).atOffset(offset).toInstant();
            }
            // 包含：日期、时间
            else if (hasYear && hasTime) {
                return LocalDateTime.of(toLocalDate(temporal), toLocalTime(temporal)).atZone(effectiveZone).toInstant();
            }
            // 包含：日期
            else if (hasYear) {
                return toLocalDate(temporal).atStartOfDay(effectiveZone).toInstant();
            }
            // 包含：时间、偏移
            else if (hasTime && hasOffset) {
                // 需要补偿日期部分（为了统一处理，补偿日期为DEFAULT_DATE）
                return OffsetTime.from(temporal).atDate(DEFAULT_EPOCH_DATE).toInstant();
            }
            // 包含：时间
            else if (hasTime) {
                // 只有时间，无偏移也无日期：补默认日期 + 默认时区
                LocalDateTime ldt = LocalDateTime.of(DEFAULT_EPOCH_DATE, toLocalTime(temporal));
                return ldt.atZone(effectiveZone).toInstant();
            }
            // 实在无法处理了，只能抛出异常了
            else {
                throw new DateTimeException("Unsupported TemporalAccessor: missing required fields");
            }
        }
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
     * 先按输入结构分流到单一可变宽度格式化器（单次解析、无异常开销），不命中时再回退到 {@link #DATE_TIME_FORMATTERS} 兼容解析器。<br>
     * 支持的输入类型：<br>
     * <ul>
     * <li>首尾空白会自动去除（如 {@code " 2025-11-14 "}）</li>
     * <li>非补零数字日期/时间：{@code 26-1-2}、{@code 1:2:3}、{@code 2026/1/2 1:2:3}、{@code 2026-1-2T1:2:3.4} 等；分隔符支持
     * {@code - / .}，日期与时间可用 {@code T} 或空格分隔</li>
     * <li>两位年份按 {@code java.time} 的 {@code yy} 规则映射到 2000-2099（如 {@code 26-1-2} → 2026-01-02）</li>
     * <li>毫秒/小数秒支持 {@code .} 与 {@code ,} 分隔；时区支持 {@code Z}、{@code +08:00}、{@code +0800}、{@code +08} 与
     * {@code [Asia/Shanghai]}</li>
     * <li>12 小时制（如 {@code 05:00 PM}）、美式 {@code M/d/yyyy}、中文 {@code yyyy年M月d日}、纯数字紧凑格式（4/6/8/12/14/17 位）</li>
     * <li>ISO 系列、RFC 1123、英文月份文本及 {@link java.util.Date#toString()} 格式（见 {@link #DATE_TIME_FORMATTERS}）</li>
     * <li>Unix 时间戳字符串：13 位视为毫秒、10 位视为秒（启发式，见下方说明）</li>
     * </ul>
     * <b>注意：</b>本方法只负责“尽可能解析出 {@link TemporalAccessor}”，并不补全缺失的日期/时间/时区。 缺失项的补全（裸时间补为 1970-01-01、无时区文本按
     * {@link ZoneUtil#getDefaultZoneId()} 默认时区补全等） 发生在 {@link OffsetDateTimeUtil#parse(String)} /
     * {@link ZonedDateTimeUtil#parse(String)} 中。<br>
     * @param text 时间文本
     * @return 时间对象{@code TemporalAccessor}，无法解析时返回{@code null}
     */
    public static TemporalAccessor parse(String text) {
        if (StringUtil.isBlank(text)) {
            return null;
        }
        // 去除首尾空白，避免 " 2025-11-14 " 这类带空格的输入解析失败
        text = text.trim();

        // 支持 Unix 时间戳字符串（毫秒 13 位 / 秒 10 位）
        // 仅当字符串为“典型时间戳长度”（10 位秒 或 13 位毫秒，可带符号）时才当作时间戳，
        // 以免误吞其他纯数字日期（如 8 位 yyyyMMdd、14 位 yyyyMMddHHmmss），
        // 后者应交由下方格式化器解析。
        // 注意：10 位与 13 位之间无法严格区分“秒”与“毫秒”，这里采用启发式判断
        // （绝对值 < 1e12 视为秒并×1000，否则视为毫秒），可能不是完全准确的。
        Instant timestamp = parseTimestamp(text);
        if (timestamp != null) {
            return timestamp;
        }

        // 规范 ISO 文本直接命中 JDK 预置解析器（最快路径）
        DateTimeFormatter isoFormatter = selectIsoFormatter(text);
        if (isoFormatter != null) {
            try {
                return isoFormatter.parse(text);
            } catch (DateTimeParseException e) {
                // 非严格 ISO 形态（如 +0800、逗号小数秒），交由可变宽度解析器处理
            }
        }

        // 结构化分流：常见格式一次命中，无需逐个格式化器抛异常尝试
        DateTimeFormatter fastFormatter = selectFormatter(text);
        if (fastFormatter != null) {
            try {
                return fastFormatter.parse(text);
            } catch (DateTimeParseException e) {
                // 快速格式失配（如非法日期值），交由兼容解析器兜底
            }
        }

        Exception lastException = null;
        for (DateTimeFormatter formatter : DATE_TIME_FORMATTERS) {
            try {
                return formatter.parse(text);
            } catch (Exception e) {
                // 逐个格式化器尝试，匹配失败则继续下一个
                lastException = e;
            }
        }
        // 所有格式化器均无法解析：记录一条警告日志便于问题溯源（仅针对非空文本）
        if (LOGGER.isWarnEnabled()) {
            LOGGER.warn("Unable to parse time string:" + text, lastException);
        }
        return null;
    }

    /** 解析纯数字 Unix 时间戳字符串（10 位秒 / 13 位毫秒，可带负号） */
    private static Instant parseTimestamp(String text) {
        int len = text.length();
        int start = text.charAt(0) == '-' ? 1 : 0;
        int digits = len - start;
        if (digits != 10 && digits != 13) {
            return null;
        }
        for (int i = start; i < len; i++) {
            char c = text.charAt(i);
            if (c < '0' || c > '9') {
                return null;
            }
        }
        try {
            long value = Long.parseLong(text);
            long millis = Math.abs(value) < 1_000_000_000_000L ? value * 1000L : value;
            return Instant.ofEpochMilli(millis);
        } catch (NumberFormatException | DateTimeException e) {
            return null;
        }
    }

    /** 规范 ISO 形态直接命中 JDK 预置解析器 */
    private static DateTimeFormatter selectIsoFormatter(String text) {
        int len = text.length();
        if (len < 10 || text.charAt(4) != '-' || text.charAt(7) != '-' //
                || !isDigits(text, 0, 4) || !isDigits(text, 5, 7) || !isDigits(text, 8, 10)) {
            return null;
        }
        if (len == 10) {
            return DateTimeFormatter.ISO_LOCAL_DATE;
        }
        char c = text.charAt(10);
        if (c == 'T' && len >= 19 && text.charAt(13) == ':' && text.charAt(16) == ':' //
                && isDigits(text, 11, 13) && isDigits(text, 14, 16) && isDigits(text, 17, 19)) {
            if (text.indexOf('[') > 0) {
                return DateTimeFormatter.ISO_ZONED_DATE_TIME;
            }
            if (text.indexOf('+', 19) > 0 || text.indexOf('-', 19) > 0 || text.charAt(len - 1) == 'Z') {
                return DateTimeFormatter.ISO_OFFSET_DATE_TIME;
            }
            return DateTimeFormatter.ISO_LOCAL_DATE_TIME;
        }
        if (c == '+' || c == '-' || c == 'Z') {
            return DateTimeFormatter.ISO_OFFSET_DATE;
        }
        return null;
    }

    /** 判断 text[from, to) 是否全为 ASCII 数字 */
    private static boolean isDigits(String text, int from, int to) {
        for (int i = from; i < to; i++) {
            char c = text.charAt(i);
            if (c < '0' || c > '9') {
                return false;
            }
        }
        return true;
    }

    /** 按数字段结构选择唯一专用解析器，避免线性试探与无效可选分支 */
    private static DateTimeFormatter selectFormatter(String text) {
        int len = text.length();
        int firstEnd = digitsEnd(text, 0);
        if (firstEnd == 0) {
            return null;
        }
        if (firstEnd == len) {
            return len < COMPACT_FORMATTERS.length ? COMPACT_FORMATTERS[len] : null;
        }
        int yearWidth = firstEnd < 4 ? firstEnd : 4;
        char sep = text.charAt(firstEnd);
        if (sep == ':') {
            return FLEXIBLE_TIME;
        }
        if (sep == '年') {
            return CHINESE_FORMATTERS[yearWidth - 1];
        }
        int sepIdx = sep == '-' ? 0 : (sep == '/' ? 1 : (sep == '.' ? 2 : -1));
        if (sepIdx < 0) {
            return null;
        }
        int secondStart = firstEnd + 1;
        int secondEnd = digitsEnd(text, secondStart);
        if (secondEnd == secondStart) {
            return null;
        }
        // yyyy-M / yyyy-DDD（后者由兼容解析器的 ISO_ORDINAL_DATE 处理）
        if (secondEnd == len || text.charAt(secondEnd) == ' ' || text.charAt(secondEnd) == 'T') {
            return YM_FORMATTERS[sepIdx][yearWidth - 1];
        }
        if (text.charAt(secondEnd) != sep) {
            return null;
        }
        int thirdStart = secondEnd + 1;
        int thirdEnd = digitsEnd(text, thirdStart);
        if (thirdEnd == thirdStart) {
            return null;
        }
        // 美式 M/d/yyyy：末段为 4 位年份且首段不超过 2 位，与 y-M-d 无歧义
        if (thirdEnd - thirdStart == 4 && firstEnd <= 2
                && (thirdEnd == len || text.charAt(thirdEnd) == ' ' || text.charAt(thirdEnd) == 'T')) {
            return US_MDY_FORMATTERS[sepIdx == 1 ? 0 : 1];
        }
        return YMD_FORMATTERS[sepIdx][yearWidth - 1];
    }

    /** 返回从 {@code from} 开始的连续 ASCII 数字结束位置 */
    private static int digitsEnd(String text, int from) {
        int i = from;
        int len = text.length();
        while (i < len) {
            char c = text.charAt(i);
            if (c < '0' || c > '9') {
                break;
            }
            i++;
        }
        return i;
    }

    private static DateTimeFormatter createYmdFormatter(char sep, int yearWidth) {
        DateTimeFormatterBuilder builder = new DateTimeFormatterBuilder().parseCaseInsensitive();
        appendYear(builder, yearWidth);
        builder.appendLiteral(sep) //
                .appendValue(ChronoField.MONTH_OF_YEAR, 1, 2, SignStyle.NOT_NEGATIVE) //
                .appendLiteral(sep) //
                .appendValue(ChronoField.DAY_OF_MONTH, 1, 2, SignStyle.NOT_NEGATIVE);
        appendTimeSuffix(builder);
        return builder.toFormatter(Locale.ENGLISH);
    }

    private static DateTimeFormatter createUsMdyFormatter(char sep) {
        DateTimeFormatterBuilder builder = new DateTimeFormatterBuilder().parseCaseInsensitive() //
                .appendValue(ChronoField.MONTH_OF_YEAR, 1, 2, SignStyle.NOT_NEGATIVE) //
                .appendLiteral(sep) //
                .appendValue(ChronoField.DAY_OF_MONTH, 1, 2, SignStyle.NOT_NEGATIVE) //
                .appendLiteral(sep) //
                .appendValue(ChronoField.YEAR, 4, 4, SignStyle.NOT_NEGATIVE);
        appendTimeSuffix(builder);
        return builder.toFormatter(Locale.ENGLISH);
    }

    private static DateTimeFormatter createYmFormatter(char sep, int yearWidth) {
        DateTimeFormatterBuilder builder = new DateTimeFormatterBuilder().parseCaseInsensitive();
        appendYear(builder, yearWidth);
        builder.appendLiteral(sep) //
                .appendValue(ChronoField.MONTH_OF_YEAR, 1, 2, SignStyle.NOT_NEGATIVE);
        return builder.toFormatter(Locale.ENGLISH);
    }

    private static DateTimeFormatter createChineseFormatter(int yearWidth) {
        DateTimeFormatterBuilder builder = new DateTimeFormatterBuilder().parseCaseInsensitive();
        appendYear(builder, yearWidth);
        builder.appendLiteral('年') //
                .appendValue(ChronoField.MONTH_OF_YEAR, 1, 2, SignStyle.NOT_NEGATIVE) //
                .appendLiteral('月') //
                .appendValue(ChronoField.DAY_OF_MONTH, 1, 2, SignStyle.NOT_NEGATIVE) //
                .appendLiteral('日');
        appendTimeSuffix(builder);
        return builder.toFormatter(Locale.ENGLISH);
    }

    private static DateTimeFormatter createTimeFormatter() {
        DateTimeFormatterBuilder builder = new DateTimeFormatterBuilder().parseCaseInsensitive();
        appendTimeBody(builder);
        appendOffset(builder);
        appendZone(builder);
        return builder.toFormatter(Locale.ENGLISH);
    }

    /** 显式构造固定宽度紧凑格式，避免 ofPattern 在不同 JDK 版本上的毫秒解析差异 */
    private static DateTimeFormatter[] createCompactFormatters() {
        DateTimeFormatter[] formatters = new DateTimeFormatter[18];
        formatters[4] = createCompactFormatter(1);
        formatters[6] = createCompactFormatter(2);
        formatters[8] = createCompactFormatter(3);
        formatters[12] = createCompactFormatter(5);
        formatters[14] = createCompactFormatter(6);
        DateTimeFormatterBuilder millisBuilder = new DateTimeFormatterBuilder();
        appendCompactFields(millisBuilder, 6);
        formatters[17] = millisBuilder.appendFraction(ChronoField.NANO_OF_SECOND, 3, 3, false) //
                .toFormatter(Locale.ROOT);
        return formatters;
    }

    private static DateTimeFormatter createCompactFormatter(int fieldCount) {
        DateTimeFormatterBuilder builder = new DateTimeFormatterBuilder();
        appendCompactFields(builder, fieldCount);
        return builder.toFormatter(Locale.ROOT);
    }

    private static void appendCompactFields(DateTimeFormatterBuilder builder, int fieldCount) {
        for (int i = 0; i < fieldCount; i++) {
            int width = COMPACT_WIDTHS[i];
            builder.appendValue(COMPACT_FIELDS[i], width, width, SignStyle.NOT_NEGATIVE);
        }
    }

    /** 年份：4 位及以上直接解析，2 位按 java.time 的 yy 规则映射到 2000-2099 */
    private static void appendYear(DateTimeFormatterBuilder builder, int yearWidth) {
        switch (yearWidth) {
        case 4:
            builder.appendValue(ChronoField.YEAR, 4, 10, SignStyle.NOT_NEGATIVE);
            break;
        case 3:
            builder.appendValue(ChronoField.YEAR, 3, 3, SignStyle.NOT_NEGATIVE);
            break;
        case 2:
            builder.appendValueReduced(ChronoField.YEAR, 2, 2, 2000);
            break;
        default:
            builder.appendValue(ChronoField.YEAR, 1, 1, SignStyle.NOT_NEGATIVE);
            break;
        }
    }

    /** 日期之后的可选时间、偏移与时区（支持 {@code T} 或空格分隔） */
    private static void appendTimeSuffix(DateTimeFormatterBuilder builder) {
        builder.optionalStart() //
                .optionalStart().appendLiteral('T').optionalEnd() //
                .optionalStart().appendLiteral(' ').optionalEnd();
        appendTimeBody(builder);
        appendOffset(builder);
        appendZone(builder);
        builder.optionalEnd();
    }

    /** 时间主体：12 小时制 AM/PM 与 24 小时制，均为可变宽度 */
    private static void appendTimeBody(DateTimeFormatterBuilder builder) {
        builder.optionalStart() //
                .appendValue(ChronoField.CLOCK_HOUR_OF_AMPM, 1, 2, SignStyle.NOT_NEGATIVE);
        appendMinuteSecond(builder);
        builder.appendLiteral(' ') //
                .appendText(ChronoField.AMPM_OF_DAY, TextStyle.SHORT) //
                .optionalEnd();
        builder.optionalStart() //
                .appendValue(ChronoField.HOUR_OF_DAY, 1, 2, SignStyle.NOT_NEGATIVE);
        appendMinuteSecond(builder);
        builder.optionalEnd();
    }

    /** 可选的分、秒与小数秒（支持 {@code .} 与 {@code ,}） */
    private static void appendMinuteSecond(DateTimeFormatterBuilder builder) {
        builder.optionalStart() //
                .appendLiteral(':') //
                .appendValue(ChronoField.MINUTE_OF_HOUR, 1, 2, SignStyle.NOT_NEGATIVE) //
                .optionalStart() //
                .appendLiteral(':') //
                .appendValue(ChronoField.SECOND_OF_MINUTE, 1, 2, SignStyle.NOT_NEGATIVE) //
                .optionalStart().appendFraction(ChronoField.NANO_OF_SECOND, 1, 9, true).optionalEnd() //
                .optionalStart().appendLiteral(',').appendFraction(ChronoField.NANO_OF_SECOND, 1, 9, false)
                .optionalEnd() //
                .optionalEnd() //
                .optionalEnd();
    }

    /** 可选时区偏移：Z、+08:00、+0800、+08 */
    private static void appendOffset(DateTimeFormatterBuilder builder) {
        builder.optionalStart().appendOffsetId().optionalEnd() //
                .optionalStart().appendOffset("+HHMM", "Z").optionalEnd() //
                .optionalStart().appendOffset("+HH", "Z").optionalEnd();
    }

    /** 可选时区区域：[Asia/Shanghai] */
    private static void appendZone(DateTimeFormatterBuilder builder) {
        builder.optionalStart().appendLiteral('[').parseCaseSensitive() //
                .appendZoneRegionId().appendLiteral(']').parseCaseInsensitive().optionalEnd();
    }
}
