package com.github.relucent.base.common.time;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoField;
import java.time.temporal.TemporalAccessor;
import java.util.Date;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.github.relucent.base.common.lang.AssertUtil;

public class LocalDateTimeUtil {

	// ==============================Fields===========================================
	/** 格式化缓存 */
	private static final Map<String, DateTimeFormatter> FORMATTER_CACHE = new ConcurrentHashMap<>();
	static {
		// JDK8 分析带毫秒的日期格式“yyyyMMddHHmmssSSS”，需要特殊处理
		// https://bugs.openjdk.java.net/browse/JDK-8031085
		// https://stackoverflow.com/questions/22588051/is-java-time-failing-to-parse-fraction-of-second
		FORMATTER_CACHE.put("yyyyMMddHHmmssSSS", new DateTimeFormatterBuilder()//
				.appendPattern("yyyyMMddHHmmss")//
				.appendValue(ChronoField.MILLI_OF_SECOND, 3)//
				.toFormatter());
	}

	// ==============================Constructors=====================================
	/**
	 * 工具类方法，实例不应在标准编程中构造。
	 */
	protected LocalDateTimeUtil() {
	}

	// ==============================Methods==========================================

	/**
	 * 日期时间转换，将{@code Date}转换为{@code LocalDateTime}
	 * @param date 日期类型 {@code Date}
	 * @return 日期时间类型{@code LocalDateTime}
	 */
	public static LocalDateTime toLocalDateTime(Date date) {
		if (date == null) {
			return null;
		}
		Instant instant = date.toInstant();
		ZoneId zone = ZoneUtil.getDefaultZoneId();
		return LocalDateTime.ofInstant(instant, zone);
	}

	/**
	 * {@link TemporalAccessor}转换为 {@link LocalDateTime}对象
	 * @param temporal 时间对象
	 * @return 日期时间对象{@code LocalDateTime}
	 */
	public static LocalDateTime toLocalDateTime(TemporalAccessor temporal) {
		return TemporalAccessorUtil.toLocalDateTime(temporal);
	}

	/**
	 * 日期时间转换，将{@code Date}转换为{@code LocalDateTime}，使用当前系统时区
	 * @param epochMilli 时间的毫秒时间戳
	 * @return 带偏移的日期时间{@code LocalDateTime}
	 */
	public static LocalDateTime ofEpochMilli(Long epochMilli) {
		return ofEpochMilli(epochMilli, ZoneUtil.getDefaultZoneId());
	}

	/**
	 * 日期时间转换，将{@code Date}转换为{@code LocalDateTime}
	 * @param epochMilli 时间的毫秒时间戳
	 * @param zoneId     时区ID
	 * @return 带偏移的日期时间{@code LocalDateTime}
	 */
	public static LocalDateTime ofEpochMilli(Long epochMilli, ZoneId zoneId) {
		return LocalDateTime.ofInstant(Instant.ofEpochMilli(epochMilli), zoneId);
	}

	/**
	 * 转换日期时间为毫秒（默认时区）
	 * @param datetime 日期时间类型 {@code LocalDateTime}
	 * @return 毫秒，日期时间为 {@code null} 时返回 {@code null}
	 */
	public static Long toEpochMilli(LocalDateTime datetime) {
		return toEpochMilli(datetime, ZoneUtil.getDefaultZoneId());
	}

	/**
	 * 转换日期时间为毫秒
	 * @param datetime 日期时间类型 {@code LocalDateTime}
	 * @param zoneId   时区ID
	 * @return 毫秒，日期时间为 {@code null} 时返回 {@code null}
	 */
	public static Long toEpochMilli(LocalDateTime datetime, ZoneId zoneId) {
		if (datetime == null) {
			return null;
		}
		Instant instant = datetime.atZone(zoneId).toInstant();
		return instant.toEpochMilli();
	}

	/**
	 * 日期时间转换，将{@code LocalDateTime}转换为{@code Date}
	 * @param datetime 日期时间类型 {@code LocalDateTime}
	 * @return 日期类型{@code Date}
	 */
	public static Date toDate(LocalDateTime datetime) {
		return toDate(datetime, ZoneUtil.getDefaultZoneId());
	}

	/**
	 * 日期时间转换，将{@code LocalDateTime}转换为{@code Date}
	 * @param datetime 日期时间类型 {@code LocalDateTime}
	 * @param zoneId   时区ID
	 * @return 日期类型{@code Date}
	 */
	public static Date toDate(LocalDateTime datetime, ZoneId zoneId) {
		Instant instant = datetime.atZone(zoneId).toInstant();
		return Date.from(instant);
	}

	/**
	 * 格式化日期对象
	 * @param datetime 日期时间
	 * @param pattern  日期时间格式
	 * @return 日期字符串
	 */
	public static String format(LocalDateTime datetime, String pattern) {
		DateTimeFormatter formatter = getFormatter(pattern);
		return formatter.format(datetime);
	}

	/**
	 * 解析日期时间字符串
	 * @param source  日期时间字符串
	 * @param pattern 日期时间格式
	 * @return 日期时间
	 */
	public static LocalDateTime parse(CharSequence source, String pattern) {
		DateTimeFormatter formatter = getFormatter(pattern);
		return toLocalDateTime(formatter.parse(source));
	}

	/**
	 * 解析日期格式字符串<br>
	 * 解析规则见 {@link DateTimeParser#parse(String)}，结果取本地日期时间部分。
	 * @param text 时间文本
	 * @return 日期时间对象{@code LocalDateTime}
	 * @throws DateTimeParseException 文本为空或无法解析时抛出
	 */
	public static LocalDateTime parse(String text) {
		return DateTimeParser.parse(text).toLocalDateTime();
	}

	// ==============================ToolMethods======================================
	/**
	 * 获得 {@code DateTimeFormatter}实例。因为 DateTimeFormatter 是线程安全的所以可以缓存起来，需要的时候引用。
	 * @param pattern 日期格式
	 * @return {@code DateTimeFormatter}实例
	 */
	private static DateTimeFormatter getFormatter(final String pattern) {
		AssertUtil.notNull(pattern, "pattern");
		DateTimeFormatter formatter = FORMATTER_CACHE.get(pattern);
		if (formatter == null) {
			formatter = DateTimeFormatter.ofPattern(pattern);
			final DateTimeFormatter previous = FORMATTER_CACHE.putIfAbsent(pattern, formatter);
			if (previous != null) {
				formatter = previous;
			}
		}
		return formatter;
	}
}
