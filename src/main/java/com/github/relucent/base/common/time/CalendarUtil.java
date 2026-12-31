package com.github.relucent.base.common.time;

import java.text.SimpleDateFormat;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeParseException;
import java.util.Calendar;
import java.util.Date;
import java.util.GregorianCalendar;

import com.github.relucent.base.common.lang.ObjectUtil;

/**
 * 日历工具类<br>
 * 注意：{@link Calendar} 自带时区（{@link Calendar#getTimeZone()}），其年月日等字段是在该时区下展开的墙上时间，
 * 而 {@link Calendar#getTimeInMillis()} 是 UTC 毫秒值、与时区无关。<br>
 * 本类中解析与格式化均沿用日历自身时区，不会改用系统默认时区。
 */
public class CalendarUtil {

	// =================================Constructors===========================================
	/**
	 * 工具类方法，实例不应在标准编程中构造。
	 */
	protected CalendarUtil() {
	}

	// =================================Methods===============================================
	/**
	 * 转换 {@link Date} 为 {@link Calendar} 类型
	 * @param date {@link Date}
	 * @return {@link Calendar}
	 */
	public static Calendar toCalendar(Date date) {
		Calendar calendar = Calendar.getInstance();
		calendar.setTime(date);
		return calendar;
	}

	/**
	 * 转换毫秒值为 {@link Calendar} 类型
	 * @param millis 时间的毫秒值
	 * @return {@link Calendar}
	 */
	public static Calendar toCalendar(long millis) {
		Calendar calendar = Calendar.getInstance();
		calendar.setTimeInMillis(millis);
		return calendar;
	}

	/**
	 * 转换 {@link LocalDateTime} 为 {@link Calendar} 类型
	 * @param localDateTime {@link LocalDateTime}
	 * @return {@link Calendar}
	 */
	public static Calendar toCalendar(final LocalDateTime localDateTime) {
		return GregorianCalendar.from(ZonedDateTime.of(localDateTime, ZoneUtil.getDefaultZoneId()));
	}

	/**
	 * 转换 {@link LocalDate} 为 {@link Calendar} 类型
	 * @param localDate {@link LocalDate}
	 * @return {@link Calendar}
	 */
	public static Calendar toCalendar(final LocalDate localDate) {
		return GregorianCalendar.from(ZonedDateTime.of(localDate, LocalTime.MIDNIGHT, ZoneUtil.getDefaultZoneId()));
	}

	/**
	 * 转换日历对象为毫秒时间戳（自 1970-01-01T00:00:00.000Z 起的毫秒数）
	 * @param calendar 日历对象
	 * @return 毫秒时间戳，日历对象为 {@code null} 时返回 {@code null}
	 */
	public static Long toEpochMilli(Calendar calendar) {
		return calendar == null ? null : calendar.getTimeInMillis();
	}

	/**
	 * 解析日期字符串为日历对象<br>
	 * 日期文本的解析规则见 {@link DateTimeParser#parse(String)}：文本自带偏移或时区时以文本为准，
	 * 不带时区时使用 {@link ZoneUtil#getDefaultZoneId()} 默认时区；返回的日历时区跟随解析结果。
	 * @param text 日期字符串
	 * @return 日历对象
	 * @throws DateTimeParseException 文本为空或无法解析时抛出
	 */
	public static Calendar parse(String text) {
		return GregorianCalendar.from(DateTimeParser.parse(text));
	}

	/**
	 * 解析日期字符串为日历对象<br>
	 * 日期文本的解析规则见 {@link DateTimeParser#parse(String, ZoneId)}。
	 * @param text   日期字符串
	 * @param zoneId 文本不带时区时使用的时区ID，为 {@code null} 时使用 {@link ZoneUtil#getDefaultZoneId()} 默认时区
	 * @return 日历对象
	 * @throws DateTimeParseException 文本为空或无法解析时抛出
	 */
	public static Calendar parse(String text, ZoneId zoneId) {
		ZoneId defaultZoneId = ObjectUtil.defaultIfNull(zoneId, ZoneUtil.getDefaultZoneId());
		return GregorianCalendar.from(DateTimeParser.parse(text, defaultZoneId));
	}

	/**
	 * 格式化日历对象为ISO格式字符串，格式为 {@code yyyy-MM-dd'T'HH:mm:ss}<br>
	 * 使用日历自身的时区（{@link Calendar#getTimeZone()}）进行格式化。
	 * @param calendar 日历对象
	 * @return 日期时间字符串，日历对象为 {@code null} 时返回 {@code null}
	 */
	public static String format(Calendar calendar) {
		return format(calendar, DateUtil.ISO8601_FORMAT);
	}

	/**
	 * 格式化日历对象为日期时间字符串 {@code yyyy-MM-dd HH:mm:ss}<br>
	 * 使用日历自身的时区（{@link Calendar#getTimeZone()}）进行格式化。
	 * @param calendar 日历对象
	 * @return 日期时间字符串，日历对象为 {@code null} 时返回 {@code null}
	 */
	public static String formatDateTime(Calendar calendar) {
		return format(calendar, DateUtil.DATETIME_FORMAT);
	}

	/**
	 * 格式化日历对象为日期字符串 {@code yyyy-MM-dd}<br>
	 * 使用日历自身的时区（{@link Calendar#getTimeZone()}）进行格式化。
	 * @param calendar 日历对象
	 * @return 日期字符串，日历对象为 {@code null} 时返回 {@code null}
	 */
	public static String formatDate(Calendar calendar) {
		return format(calendar, DateUtil.DATE_FORMAT);
	}

	/**
	 * 格式化日历对象<br>
	 * 使用日历自身的时区（{@link Calendar#getTimeZone()}）进行格式化，不随系统默认时区变化。
	 * @param calendar 日历对象
	 * @param pattern  日期格式
	 * @return 日期时间字符串，日历对象为 {@code null} 时返回 {@code null}
	 */
	public static String format(Calendar calendar, String pattern) {
		if (calendar == null) {
			return null;
		}
		// SimpleDateFormat 不是线程安全的，因此每次调用都新建实例，不要优化为静态缓存
		SimpleDateFormat format = new SimpleDateFormat(pattern);
		// 日历字段按其自身时区展开，格式化时必须沿用该时区，不能用系统默认时区
		format.setTimeZone(calendar.getTimeZone());
		return format.format(calendar.getTime());
	}

	/**
	 * 得到某一时间指定周期的起始时间
	 * @param calendar 指定的时间
	 * @param unit     指定的单位类型
	 * @return 指定时间指定周期的起始时间
	 */
	public static Calendar getBegin(Calendar calendar, DateUnit unit) {
		// 结果日历沿用入参日历的时区，避免跨时区时字段与瞬时值错位
		Calendar begin = Calendar.getInstance(calendar.getTimeZone());
		switch (unit) {
		case YEAR: {// 年
			int year = calendar.get(Calendar.YEAR);
			begin.set(year, Calendar.JANUARY, 1, 0, 0, 0);// 年1月1日0时0分0秒
			break;
		}
		case HALFYEAR: {// 半年
			int halfYear = getFieldValue(calendar, DateUnit.HALFYEAR);
			int year = calendar.get(Calendar.YEAR);
			int month = halfYear == 0 ? Calendar.JANUARY : Calendar.JULY;// [01月|07月]
			begin.set(year, month, 1, 0, 0, 0);// 年月日时分秒
			break;
		}
		case QUARTER: {// 季度
			int year = calendar.get(Calendar.YEAR);
			int quarter = getFieldValue(calendar, DateUnit.QUARTER); // 季度(1-4)
			int month = (quarter - 1) * 3;// 季度的开始月 JANUARY_01|APRIL_04|JULY_07|OCTOBER_10
			begin.set(year, month, 1, 0, 0, 0);// 年月日时分秒
			break;
		}
		case MONTH: {// 月份
			int year = calendar.get(Calendar.YEAR);
			int month = calendar.get(Calendar.MONTH);
			begin.set(year, month, 1, 0, 0, 0);// 年月日时分秒
			break;
		}
		case DATE: {// 日期
			int year = calendar.get(Calendar.YEAR);
			int month = calendar.get(Calendar.MONTH);
			int date = calendar.get(Calendar.DATE);
			begin.set(year, month, date, 0, 0, 0);// 年月日时分秒
			break;
		}
		case HOUR_OF_DAY: {// 小时(0-23)
			int year = calendar.get(Calendar.YEAR);
			int month = calendar.get(Calendar.MONTH);
			int date = calendar.get(Calendar.DATE);
			int hourOfDay = calendar.get(Calendar.HOUR_OF_DAY);
			begin.set(year, month, date, hourOfDay, 0, 0);// 年月日时分秒
			break;
		}
		case MINUTE: {// 分钟(0-59)
			int year = calendar.get(Calendar.YEAR);
			int month = calendar.get(Calendar.MONTH);
			int date = calendar.get(Calendar.DATE);
			int hourOfDay = calendar.get(Calendar.HOUR_OF_DAY);
			int minute = calendar.get(Calendar.MINUTE);
			begin.set(year, month, date, hourOfDay, minute, 0);// 年月日时分秒
			break;
		}
		case SECOND: {// 秒(0-59)
			int year = calendar.get(Calendar.YEAR);
			int month = calendar.get(Calendar.MONTH);
			int date = calendar.get(Calendar.DATE);
			int hourOfDay = calendar.get(Calendar.HOUR_OF_DAY);
			int minute = calendar.get(Calendar.MINUTE);
			int second = calendar.get(Calendar.SECOND);
			begin.set(year, month, date, hourOfDay, minute, second);// 年月日时分秒
			break;
		}
		case WEEK: {// 周(周一为一周的开始)
			begin = getBegin(calendar, DateUnit.DATE);// 先对齐到当天0点
			begin.add(Calendar.DATE, -daysFromMonday(begin));// 再回退到本周周一
			break;
		}
		default:
			// Ignore
		}
		begin.set(Calendar.MILLISECOND, 0);// 毫秒
		return begin;
	}

	/**
	 * 计算日历时间距离其所在周周一的天数<br>
	 * {@link Calendar#DAY_OF_WEEK} 以周日为一周第一天（SUNDAY=1 ... SATURDAY=7）， 换算为「周一为第0天」的偏移量
	 */
	private static int daysFromMonday(Calendar calendar) {
		return (calendar.get(Calendar.DAY_OF_WEEK) + 5) % 7;
	}

	/**
	 * 得到某一时间指定周期的結束时间
	 * <p>
	 * 注：对于月/季度/半年这类需要推算月末的周期，实现会先把日期置为 1，再用 {@link Calendar#getActualMaximum(int)} 取得该月实际天数，避免「当月天数少于原日期」时 被
	 * {@link Calendar} 自动滚动到下一个月（例如 1月31日 当月最大天数为 31，而 2月31日 会滚到 3月）。
	 * @param calendar 指定的时间
	 * @param unit     指定的单位类型
	 * @return 指定时间指定周期的結束时间
	 */
	public static Calendar getEnd(Calendar calendar, DateUnit unit) {
		// 结果日历沿用入参日历的时区，避免跨时区时字段与瞬时值错位
		Calendar end = Calendar.getInstance(calendar.getTimeZone());
		switch (unit) {
		case YEAR: { // 年
			int year = calendar.get(Calendar.YEAR);
			end.set(year, Calendar.DECEMBER, 31, 23, 59, 59);// 年12月31日23时59分59秒
			break;
		}
		case HALFYEAR: {// 半年
			int halfYear = getFieldValue(calendar, DateUnit.HALFYEAR);
			int year = calendar.get(Calendar.YEAR);
			int month = halfYear == 0 ? Calendar.JUNE : Calendar.DECEMBER;// [06月|12月]
			end.set(Calendar.YEAR, year);// 年
			end.set(Calendar.MONTH, month);// 月
			end.set(Calendar.DATE, 1);
			int dayOfEndMonth = end.getActualMaximum(Calendar.DAY_OF_MONTH);// 该月天数
			end.set(Calendar.DATE, dayOfEndMonth);// 日
			end.set(Calendar.HOUR_OF_DAY, 23); // 时
			end.set(Calendar.MINUTE, 59);// 分
			end.set(Calendar.SECOND, 59);// 秒
			break;
		}
		case QUARTER: {// 季度
			int quarter = getFieldValue(calendar, DateUnit.QUARTER);// 季度(1-4)
			int endMonth = (quarter - 1) * 3 + 2;// 季度的结束月 MARCH_03|JUNE_06|SEPTEMBER_09|DECEMBER_12
			int year = calendar.get(Calendar.YEAR);
			end.set(Calendar.YEAR, year);
			end.set(Calendar.MONTH, endMonth);
			end.set(Calendar.DATE, 1);
			int dayOfEndMonth = end.getActualMaximum(Calendar.DAY_OF_MONTH);// 该月天数
			end.set(Calendar.DATE, dayOfEndMonth);// 日
			end.set(Calendar.HOUR_OF_DAY, 23); // 时
			end.set(Calendar.MINUTE, 59);// 分
			end.set(Calendar.SECOND, 59);// 秒
			break;
		}
		case MONTH: {// 月份
			int year = calendar.get(Calendar.YEAR);
			int month = calendar.get(Calendar.MONTH);
			end.set(Calendar.YEAR, year);
			end.set(Calendar.MONTH, month);
			end.set(Calendar.DATE, 1);
			int dayOfEndMonth = end.getActualMaximum(Calendar.DAY_OF_MONTH);// 该月天数
			end.set(Calendar.DATE, dayOfEndMonth);// 日
			end.set(Calendar.HOUR_OF_DAY, 23); // 时
			end.set(Calendar.MINUTE, 59);// 分
			end.set(Calendar.SECOND, 59);// 秒
			break;
		}
		case DATE: {// 日期
			int year = calendar.get(Calendar.YEAR);
			int month = calendar.get(Calendar.MONTH);
			int date = calendar.get(Calendar.DATE);
			end.set(year, month, date, 23, 59, 59);// 年月日时分秒
			break;
		}
		case HOUR_OF_DAY: {// 小时(0-23)
			int year = calendar.get(Calendar.YEAR);
			int month = calendar.get(Calendar.MONTH);
			int date = calendar.get(Calendar.DATE);
			int hourOfDay = calendar.get(Calendar.HOUR_OF_DAY);
			end.set(year, month, date, hourOfDay, 59, 59);// 年月日时分秒
			break;
		}
		case MINUTE: {// 分钟(0-59)
			int year = calendar.get(Calendar.YEAR);
			int month = calendar.get(Calendar.MONTH);
			int date = calendar.get(Calendar.DATE);
			int hourOfDay = calendar.get(Calendar.HOUR_OF_DAY);
			int minute = calendar.get(Calendar.MINUTE);
			end.set(year, month, date, hourOfDay, minute, 59);// 年月日时分秒
			break;
		}
		case SECOND: {// 秒(0-59)
			int year = calendar.get(Calendar.YEAR);
			int month = calendar.get(Calendar.MONTH);
			int date = calendar.get(Calendar.DATE);
			int hourOfDay = calendar.get(Calendar.HOUR_OF_DAY);
			int minute = calendar.get(Calendar.MINUTE);
			int second = calendar.get(Calendar.SECOND);
			end.set(year, month, date, hourOfDay, minute, second);// 年月日时分秒
			break;
		}
		case WEEK: {// 周(周日为一周的结束)
			end = getEnd(calendar, DateUnit.DATE);// 先对齐到当天末尾
			end.add(Calendar.DATE, 6 - daysFromMonday(end));// 再前进到本周周日
			break;
		}
		default:
			// Ignore
		}
		end.set(Calendar.MILLISECOND, 999);// 毫秒
		return end;
	}

	/**
	 * 返回给定日历给定周期类型字段的值。<br>
	 * 返回值的取值范围：<br>
	 * <ul>
	 * <li>{@link DateUnit#YEAR} 返回年份（如 2026）</li>
	 * <li>{@link DateUnit#HALFYEAR} 返回 0(上半年) 或 1(下半年)</li>
	 * <li>{@link DateUnit#QUARTER} 返回季度 1-4</li>
	 * <li>{@link DateUnit#MONTH} 返回月份 0-11（注意取值与 {@link Calendar#MONTH} 一致，从 0 开始，即 0 表示一月）</li>
	 * <li>{@link DateUnit#DATE} 返回日期 1-31</li>
	 * <li>{@link DateUnit#WEEK} 返回周内天序号 1-7（周一=1 ... 周日=7，与 {@link DayOfWeek#getValue()} 一致）</li>
	 * </ul>
	 * 不支持的周期类型返回 {@code -1}
	 * @param calendar 时间
	 * @param unit     指定的单位类型
	 * @return 日历字段的值
	 */
	public static int getFieldValue(Calendar calendar, DateUnit unit) {
		switch (unit) {
		case YEAR: // 年
			return calendar.get(Calendar.YEAR);
		case HALFYEAR:// 半年
			return calendar.get(Calendar.MONTH) < Calendar.JULY ? 0 : 1;// 小于[7月]
		case QUARTER:// 季度
			return calendar.get(Calendar.MONTH) / 3 + 1; // 月份0-11映射为季度1-4
		case MONTH:// 月份
			return calendar.get(Calendar.MONTH);
		case DATE:// 日期
			return calendar.get(Calendar.DAY_OF_MONTH);
		case WEEK:// 周内天序号(周一=1 ... 周日=7)
			return daysFromMonday(calendar) + 1;
		default:
			return -1;
		}
	}
}
