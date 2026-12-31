package com.github.relucent.base.common.time;

import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.time.format.SignStyle;
import java.time.format.TextStyle;
import java.time.temporal.ChronoField;
import java.time.temporal.TemporalAccessor;
import java.time.temporal.TemporalQueries;
import java.util.Locale;
import java.util.Objects;

import com.github.relucent.base.common.lang.StringUtil;
import com.github.relucent.base.common.logging.Logger;

/**
 * 日期时间解析器<br>
 * 汇总 time 包的日期文本解析逻辑，解析结果统一为 {@link ZonedDateTime}。<br>
 * 时区优先级：文本偏移 &gt; 文本时区 &gt; 默认时区<br>
 * 默认时区取 {@link DateTimeParseOptions#getDefaultZoneId()}，未设置时为 {@link ZoneUtil#getDefaultZoneId()}。<br>
 * 解析失败或日期值非法（如 2 月 30 日）时抛出 {@link DateTimeParseException}。<br>
 * 默认约定可通过 {@link DateTimeParseOptions} 调整：时间戳识别方式、两位年份、数字日期的月日顺序。<br>
 * 只有时间、只有年月、只有年等不完整输入会按约定补全，补全值仅作占位，不具备业务含义。
 * 
 * <pre>
 * 〖支持格式〗
 *
 * 1. ISO 标准格式
 *    2025-11-14T17:00:00+08:00[Asia/Shanghai]    带偏移与区域
 *    2025-11-14T17:00:00+08:00                   ISO 偏移日期时间
 *    2025-11-14T17:00:00Z                        UTC 瞬时时间
 *    2025-11-14T17:00:00                         本地日期时间
 *    2025-11-14 / 17:00:00 / 2025-11-14+08:00    仅日期 / 仅时间 / 日期加偏移
 *    2025-318 / 2025-318+08:00                   年积日
 *    Fri, 14 Nov 2025 17:00:00 GMT               RFC 1123
 *
 * 2. 常规日期时间（分隔符 - / .，月日时分秒可不补零，T 或空格分隔）
 *    2025-11-14 17:00:00 / 2025/11/14 17:00:00.123
 *    2025-1-4 / 2025-1-4 9:5 / 2025.1.4 9:5:3 / 2025/1/4T1:2:3
 *    26-1-2T1:2:3 / 2025-11-14 17:00 / 2025-11-14 13
 *    2025-11-14 / 2025/11/14 / 2025-11
 *    2026 / 2025
 *
 * 3. 12 小时制（AM/PM 英文）
 *    5:02 pm / 2025-11-14 5:02 PM / 11:02:03 AM
 *
 * 4. 美式日期（月/日/年，可用 DateTimeParseOptions#withDateOrder 调整）
 *    11/14/2025 / 11-14-2025 / 11/14/2025 5:02 PM / 1/2/25
 *
 * 5. 中文日期
 *    2026年1月2日 / 2026年1月2日 1:2:3
 *
 * 6. 英文文本日期
 *    30 Jun 2017 2:40 PM / Jun 30, 2017 14:30 / Jun 30, 2017
 *    Fri Nov 14 17:00:00 CST 2025
 *
 * 7. 纯数字紧凑格式（按位数区分）
 *    4 位 yyyy / 6 位 yyyyMM / 8 位 yyyyMMdd
 *    12 位 yyyyMMddHHmm / 14 位 yyyyMMddHHmmss / 17 位 yyyyMMddHHmmssSSS
 *
 * 8. Unix 时间戳（13 位毫秒 / 10 位秒，可带负号，可用 DateTimeParseOptions#withTimestampMode 调整）
 *    1700000000000 / 1700000000
 *
 * 小数秒支持 . 与 , 分隔；时区支持 Z、+08:00、+0800、+08、[Asia/Shanghai]
 * 缺失项补全：无时间补 00:00:00，无日期补 1970-01-01，无日补 1 日
 * 两位年份默认映射到 2000-2099
 * </pre>
 */
public class DateTimeParser {

    // ==============================Fields=========================================
    /** 日志器 */
    private static final Logger LOGGER = Logger.getLogger(DateTimeParser.class);

    /** 缺失日期时的默认日期（Unix Epoch 的日期部分，时区在 toZonedDateTime 中统一补全） */
    private static final LocalDate DEFAULT_EPOCH_DATE = LocalDate.of(1970, 1, 1);

    /**
     * 兜底解析器列表<br>
     * 只保留快速路径识别不了的格式（年积日、RFC 1123、英文文本日期、紧凑日期带偏移），其余格式已由上方预建解析器处理。
     */
    private static final DateTimeFormatter[] FALLBACK_FORMATTERS = { //
            DateTimeFormatter.ISO_ORDINAL_DATE, // 2025-318、2025-318+08:00
            DateTimeFormatter.RFC_1123_DATE_TIME, // Fri, 14 Nov 2025 17:00:00 GMT
            DateTimeFormatter.BASIC_ISO_DATE, // 20261231+0800（紧凑日期带偏移）
            DateTimeFormatter.ofPattern("d MMM uuuu h:m a", Locale.ENGLISH) //
                    .withResolverStyle(ResolverStyle.STRICT), // 30 Jun 2017 2:40 PM
            DateTimeFormatter.ofPattern("MMM d, uuuu HH:mm", Locale.ENGLISH) //
                    .withResolverStyle(ResolverStyle.STRICT), // Jun 30, 2017 14:30
            DateTimeFormatter.ofPattern("MMM d, uuuu", Locale.ENGLISH) //
                    .withResolverStyle(ResolverStyle.STRICT), // Jun 30, 2017
            DateTimeFormatter.ofPattern("EEE MMM dd HH:mm:ss zzz uuuu", Locale.ENGLISH) //
                    .withResolverStyle(ResolverStyle.STRICT) // Date#toString
    };

    /** 日期分隔符候选（下标即分流索引） */
    private static final char[] DATE_SEPARATORS = { '-', '/', '.' };
    /** 按「分隔符 × 年份宽度(1-4)」预建的 y-M-d 专用解析器 */
    private static final DateTimeFormatter[][] YMD_FORMATTERS = new DateTimeFormatter[3][4];
    /** 按「分隔符 × 年份宽度(1-4)」预建的 y-M 专用解析器 */
    private static final DateTimeFormatter[][] YM_FORMATTERS = new DateTimeFormatter[3][4];
    /** 按年份宽度(1-4)预建的中文日期专用解析器 */
    private static final DateTimeFormatter[] CHINESE_FORMATTERS = new DateTimeFormatter[4];
    /** 按「分隔符 × 年份宽度(2位:0 / 4位:1)」预建的 M/d/y 解析器 */
    private static final DateTimeFormatter[][] MONTH_DAY_FORMATTERS = new DateTimeFormatter[3][2];
    /** 按「分隔符 × 年份宽度(2位:0 / 4位:1)」预建的 d/M/y 解析器 */
    private static final DateTimeFormatter[][] DAY_MONTH_FORMATTERS = new DateTimeFormatter[3][2];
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
            for (int y = 0; y < 2; y++) {
                MONTH_DAY_FORMATTERS[s][y] = createNumericDateFormatter(DATE_SEPARATORS[s], false, y == 0);
                DAY_MONTH_FORMATTERS[s][y] = createNumericDateFormatter(DATE_SEPARATORS[s], true, y == 0);
            }
        }
        for (int y = 1; y <= 4; y++) {
            CHINESE_FORMATTERS[y - 1] = createChineseFormatter(y);
        }
    }

    // ==============================Constructors===================================
    /**
     * 工具类方法，实例不应在标准编程中构造。
     */
    protected DateTimeParser() {

    }

    // ==============================Methods========================================
    /**
     * 使用默认配置和 {@link ZoneUtil#getDefaultZoneId()} 默认时区解析日期文本
     * @param text 日期文本
     * @return 带时区的日期时间对象
     * @throws DateTimeParseException 文本为空或无法解析时抛出
     */
    public static ZonedDateTime parse(String text) {
        return parse(text, DateTimeParseOptions.DEFAULT);
    }

    /**
     * 使用默认配置和指定默认时区解析日期文本<br>
     * 文本自带偏移或时区时以文本为准，不带时区时按 {@code defaultZoneId} 补齐。
     * @param text          日期文本
     * @param defaultZoneId 默认时区ID，不能为 {@code null}
     * @return 带时区的日期时间对象
     * @throws DateTimeParseException 文本为空或无法解析时抛出
     */
    public static ZonedDateTime parse(String text, ZoneId defaultZoneId) {
        Objects.requireNonNull(defaultZoneId, "defaultZoneId");
        return parse(text, DateTimeParseOptions.DEFAULT.withDefaultZoneId(defaultZoneId));
    }

    /**
     * 使用指定配置解析日期文本<br>
     * 文本自带偏移或时区时以文本为准；文本不带时区时按配置中的默认时区补齐，未设置时使用 {@link ZoneUtil#getDefaultZoneId()}。
     * @param text    日期文本
     * @param options 解析配置
     * @return 带时区的日期时间对象
     * @throws DateTimeParseException 文本为空或无法解析时抛出
     */
    public static ZonedDateTime parse(String text, DateTimeParseOptions options) {
        Objects.requireNonNull(text, "text");
        Objects.requireNonNull(options, "options");
        TemporalAccessor temporal = parseRaw(text, options);
        if (temporal == null) {
            throw new DateTimeParseException("Unable to parse time string: " + text, text, 0);
        }
        ZoneId zone = options.getDefaultZoneId() == null ? ZoneUtil.getDefaultZoneId() : options.getDefaultZoneId();
        return toZonedDateTime(temporal, zone);
    }

    /**
     * 解析日期文本为原始时间对象<br>
     * 不补默认时区，无法解析时返回 {@code null}，供旧工具类保留宽容解析语义。
     * @param text 日期文本
     * @return 时间对象，无法解析时返回 {@code null}
     */
    static TemporalAccessor parseRaw(String text) {
        return parseRaw(text, DateTimeParseOptions.DEFAULT);
    }

    /**
     * 按指定配置解析日期文本为原始时间对象<br>
     * 不补默认时区，无法解析时返回 {@code null}。
     * @param text    日期文本
     * @param options 解析配置
     * @return 时间对象，无法解析时返回 {@code null}
     */
    static TemporalAccessor parseRaw(String text, DateTimeParseOptions options) {
        if (StringUtil.isBlank(text)) {
            return null;
        }
        // 去除首尾空白，避免 " 2025-11-14 " 这类带空格的输入解析失败
        text = text.trim();

        // 纯数字文本可能为 Unix 时间戳，按配置决定是否识别以及按秒还是毫秒解释
        Instant timestamp = parseTimestamp(text, options.getTimestampMode());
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
        DateTimeFormatter fastFormatter = selectFormatter(text, options);
        if (fastFormatter != null) {
            try {
                return fastFormatter.parse(text);
            } catch (DateTimeParseException e) {
                // 快速格式失配（如非法日期值），交由兼容解析器兜底
            }
        }

        Exception lastException = null;
        for (DateTimeFormatter formatter : FALLBACK_FORMATTERS) {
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

    /**
     * 将时间对象转换为带时区的日期时间<br>
     * 时区优先级：文本偏移 &gt; 文本时区 &gt; 默认时区。
     * @param temporal      时间对象
     * @param defaultZoneId 默认时区ID
     * @return 带时区的日期时间对象
     */
    static ZonedDateTime toZonedDateTime(TemporalAccessor temporal, ZoneId defaultZoneId) {
        if (temporal instanceof Instant) {
            return ((Instant) temporal).atZone(defaultZoneId);
        }
        if (temporal instanceof ZonedDateTime) {
            return (ZonedDateTime) temporal;
        }
        // 无日期与时间字段，仅含时间戳字段（如 ISO_INSTANT 解析结果）
        boolean hasYear = temporal.isSupported(ChronoField.YEAR);
        boolean hasTime = temporal.isSupported(ChronoField.HOUR_OF_DAY);
        if (!hasYear && !hasTime) {
            if (temporal.isSupported(ChronoField.INSTANT_SECONDS)) {
                return Instant.from(temporal).atZone(defaultZoneId);
            }
            throw new DateTimeException("Unsupported TemporalAccessor: missing required fields");
        }
        LocalDate date = hasYear ? TemporalAccessorUtil.toLocalDate(temporal) : DEFAULT_EPOCH_DATE;
        LocalTime time = hasTime ? TemporalAccessorUtil.toLocalTime(temporal) : LocalTime.MIDNIGHT;
        LocalDateTime localDateTime = LocalDateTime.of(date, time);

        ZoneOffset offset = temporal.isSupported(ChronoField.OFFSET_SECONDS) //
                ? ZoneOffset.ofTotalSeconds(TemporalAccessorUtil.get(temporal, ChronoField.OFFSET_SECONDS)) //
                : null;
        ZoneId zone = temporal.query(TemporalQueries.zoneId());
        if (zone != null) {
            return offset == null ? localDateTime.atZone(zone) //
                    : ZonedDateTime.ofInstant(localDateTime.toInstant(offset), zone);
        }
        if (offset != null) {
            return localDateTime.atOffset(offset).toZonedDateTime();
        }
        return localDateTime.atZone(defaultZoneId);
    }

    /** 解析纯数字 Unix 时间戳字符串，按配置识别秒与毫秒 */
    private static Instant parseTimestamp(String text, DateTimeParseOptions.TimestampMode mode) {
        int len = text.length();
        int start = text.charAt(0) == '-' ? 1 : 0;
        int digits = len - start;
        boolean matched;
        switch (mode) {
        case AUTO:
            matched = digits == 10 || digits == 13;
            break;
        case SECONDS:
            matched = digits == 10;
            break;
        case MILLIS:
            matched = digits == 13;
            break;
        default:
            matched = false;
            break;
        }
        if (!matched) {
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
            return digits == 13 ? Instant.ofEpochMilli(value) : Instant.ofEpochSecond(value);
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
            int bracketIdx = text.indexOf('[');
            if (bracketIdx > 19) {
                // ISO_ZONED_DATE_TIME 要求方括号前带偏移；否则交由可变宽度解析器处理
                for (int i = 19; i < bracketIdx; i++) {
                    char zoneChar = text.charAt(i);
                    if (zoneChar == '+' || zoneChar == '-' || zoneChar == 'Z') {
                        return DateTimeFormatter.ISO_ZONED_DATE_TIME;
                    }
                }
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
    private static DateTimeFormatter selectFormatter(String text, DateTimeParseOptions options) {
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
            return rejectTwoDigitYear(yearWidth, options) ? null : CHINESE_FORMATTERS[yearWidth - 1];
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
        // yyyy-M / yyyy-DDD（后者由兜底解析器的 ISO_ORDINAL_DATE 处理）
        if (secondEnd == len || text.charAt(secondEnd) == ' ' || text.charAt(secondEnd) == 'T') {
            return rejectTwoDigitYear(yearWidth, options) ? null : YM_FORMATTERS[sepIdx][yearWidth - 1];
        }
        if (text.charAt(secondEnd) != sep) {
            return null;
        }
        int thirdStart = secondEnd + 1;
        int thirdEnd = digitsEnd(text, thirdStart);
        if (thirdEnd == thirdStart) {
            return null;
        }
        int thirdWidth = thirdEnd - thirdStart;
        boolean endOfDate = thirdEnd == len || text.charAt(thirdEnd) == ' ' || text.charAt(thirdEnd) == 'T';
        // 月日年形态：末段为 4 位或 2 位年份且首段不超过 2 位，与年-月-日无歧义
        if (firstEnd <= 2 && (thirdWidth == 4 || thirdWidth == 2) && endOfDate) {
            if (thirdWidth == 2 && rejectTwoDigitYear(thirdWidth, options)) {
                return null;
            }
            return selectNumericDateFormatter(text, firstEnd, secondStart, secondEnd, sepIdx, thirdWidth == 2, options);
        }
        return rejectTwoDigitYear(yearWidth, options) ? null : YMD_FORMATTERS[sepIdx][yearWidth - 1];
    }

    /** 是否拒绝两位年份 */
    private static boolean rejectTwoDigitYear(int yearWidth, DateTimeParseOptions options) {
        return yearWidth == 2 && options.getTwoDigitYearMode() == DateTimeParseOptions.TwoDigitYearMode.REJECT;
    }

    /** 按配置的月日顺序选择数字日期解析器 */
    private static DateTimeFormatter selectNumericDateFormatter(String text, int firstEnd, int secondStart,
            int secondEnd, int sepIdx, boolean twoDigitYear, DateTimeParseOptions options) {
        int yearIdx = twoDigitYear ? 0 : 1;
        DateTimeParseOptions.DateOrder order = options.getDateOrder();
        if (order == DateTimeParseOptions.DateOrder.MONTH_DAY) {
            return MONTH_DAY_FORMATTERS[sepIdx][yearIdx];
        }
        if (order == DateTimeParseOptions.DateOrder.DAY_MONTH) {
            return DAY_MONTH_FORMATTERS[sepIdx][yearIdx];
        }
        // 仅接受能唯一确定月日顺序的输入
        int first = parseInt(text, 0, firstEnd);
        int second = parseInt(text, secondStart, secondEnd);
        if (first <= 12 && second <= 12) {
            return null;
        }
        return first > 12 ? DAY_MONTH_FORMATTERS[sepIdx][yearIdx] : MONTH_DAY_FORMATTERS[sepIdx][yearIdx];
    }

    /** 解析 ASCII 数字区间（调用方保证区间内均为数字且长度不超过 4） */
    private static int parseInt(String text, int from, int to) {
        int value = 0;
        for (int i = from; i < to; i++) {
            value = value * 10 + (text.charAt(i) - '0');
        }
        return value;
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
        return strictFormatter(builder);
    }

    /** 构造月/日/年或日/月/年解析器，支持 2 位与 4 位年份 */
    private static DateTimeFormatter createNumericDateFormatter(char sep, boolean dayFirst, boolean twoDigitYear) {
        ChronoField firstField = dayFirst ? ChronoField.DAY_OF_MONTH : ChronoField.MONTH_OF_YEAR;
        ChronoField secondField = dayFirst ? ChronoField.MONTH_OF_YEAR : ChronoField.DAY_OF_MONTH;
        DateTimeFormatterBuilder builder = new DateTimeFormatterBuilder().parseCaseInsensitive() //
                .appendValue(firstField, 1, 2, SignStyle.NOT_NEGATIVE) //
                .appendLiteral(sep) //
                .appendValue(secondField, 1, 2, SignStyle.NOT_NEGATIVE) //
                .appendLiteral(sep);
        if (twoDigitYear) {
            builder.appendValueReduced(ChronoField.YEAR, 2, 2, 2000);
        } else {
            builder.appendValue(ChronoField.YEAR, 4, 4, SignStyle.NOT_NEGATIVE);
        }
        appendTimeSuffix(builder);
        return strictFormatter(builder);
    }

    private static DateTimeFormatter createYmFormatter(char sep, int yearWidth) {
        DateTimeFormatterBuilder builder = new DateTimeFormatterBuilder().parseCaseInsensitive();
        appendYear(builder, yearWidth);
        builder.appendLiteral(sep) //
                .appendValue(ChronoField.MONTH_OF_YEAR, 1, 2, SignStyle.NOT_NEGATIVE);
        return strictFormatter(builder);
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
        return strictFormatter(builder);
    }

    private static DateTimeFormatter createTimeFormatter() {
        DateTimeFormatterBuilder builder = new DateTimeFormatterBuilder().parseCaseInsensitive();
        appendTimeBody(builder);
        appendOffset(builder);
        appendZone(builder);
        return strictFormatter(builder);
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
        formatters[17] = strictFormatter(
                millisBuilder.appendFraction(ChronoField.NANO_OF_SECOND, 3, 3, false));
        return formatters;
    }

    private static DateTimeFormatter createCompactFormatter(int fieldCount) {
        DateTimeFormatterBuilder builder = new DateTimeFormatterBuilder();
        appendCompactFields(builder, fieldCount);
        return strictFormatter(builder);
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

    /** 生成严格解析（拒绝 2 月 30 日这类不存在的日历日期）的格式化器 */
    private static DateTimeFormatter strictFormatter(DateTimeFormatterBuilder builder) {
        return builder.toFormatter(Locale.ENGLISH).withResolverStyle(ResolverStyle.STRICT);
    }
}
