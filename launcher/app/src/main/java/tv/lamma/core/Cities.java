package tv.lamma.core;

import java.util.ArrayList;
import java.util.List;

/** The cities Lamma offers for prayer times, by country. The first city of a country is its default. */
public final class Cities {

    public static final class City {
        public final String country, id, arabic, english;
        public final double latitude, longitude;

        City(String country, String id, String arabic, String english, double latitude, double longitude) {
            this.country = country;
            this.id = id;
            this.arabic = arabic;
            this.english = english;
            this.latitude = latitude;
            this.longitude = longitude;
        }

        public String name(boolean inArabic) {
            return inArabic ? arabic : english;
        }
    }

    private static final City[] ALL = {
            new City("IQ", "baghdad", "بغداد", "Baghdad", 33.3152, 44.3661),
            new City("IQ", "basra", "البصرة", "Basra", 30.5085, 47.7804),
            new City("IQ", "mosul", "الموصل", "Mosul", 36.3489, 43.1577),
            new City("IQ", "erbil", "أربيل", "Erbil", 36.1911, 44.0092),
            new City("IQ", "najaf", "النجف", "Najaf", 32.0000, 44.3350),
            new City("IQ", "karbala", "كربلاء", "Karbala", 32.6160, 44.0249),
            new City("IQ", "kirkuk", "كركوك", "Kirkuk", 35.4681, 44.3922),
            new City("IQ", "sulaymaniyah", "السليمانية", "Sulaymaniyah", 35.5613, 45.4306),
            new City("AE", "abudhabi", "أبوظبي", "Abu Dhabi", 24.4539, 54.3773),
            new City("AE", "dubai", "دبي", "Dubai", 25.2048, 55.2708),
            new City("AE", "sharjah", "الشارقة", "Sharjah", 25.3463, 55.4209),
            new City("AE", "alain", "العين", "Al Ain", 24.2075, 55.7447),
            new City("OM", "muscat", "مسقط", "Muscat", 23.5880, 58.3829),
            new City("OM", "salalah", "صلالة", "Salalah", 17.0151, 54.0924),
            new City("OM", "sohar", "صحار", "Sohar", 24.3461, 56.7075),
            new City("SA", "riyadh", "الرياض", "Riyadh", 24.7136, 46.6753),
            new City("SA", "makkah", "مكة المكرمة", "Makkah", 21.3891, 39.8579),
            new City("SA", "madinah", "المدينة المنورة", "Madinah", 24.5247, 39.5692),
            new City("SA", "jeddah", "جدة", "Jeddah", 21.4858, 39.1925),
            new City("SA", "dammam", "الدمام", "Dammam", 26.4207, 50.0888),
            new City("JO", "amman", "عمّان", "Amman", 31.9539, 35.9106),
            new City("JO", "irbid", "إربد", "Irbid", 32.5568, 35.8469),
            new City("JO", "aqaba", "العقبة", "Aqaba", 29.5321, 35.0063),
            new City("LB", "beirut", "بيروت", "Beirut", 33.8938, 35.5018),
            new City("LB", "tripoli", "طرابلس", "Tripoli", 34.4367, 35.8497),
            new City("LB", "sidon", "صيدا", "Sidon", 33.5571, 35.3729),
            new City("SY", "damascus", "دمشق", "Damascus", 33.5138, 36.2765),
            new City("SY", "aleppo", "حلب", "Aleppo", 36.2021, 37.1343),
            new City("SY", "homs", "حمص", "Homs", 34.7324, 36.7137),
            new City("SY", "latakia", "اللاذقية", "Latakia", 35.5317, 35.7901),
            new City("BH", "manama", "المنامة", "Manama", 26.2285, 50.5860),
            new City("BH", "muharraq", "المحرق", "Muharraq", 26.2572, 50.6119),
            new City("QA", "doha", "الدوحة", "Doha", 25.2854, 51.5310),
            new City("QA", "alkhor", "الخور", "Al Khor", 25.6839, 51.5058),
            new City("KW", "kuwait", "مدينة الكويت", "Kuwait City", 29.3759, 47.9774),
            new City("KW", "ahmadi", "الأحمدي", "Ahmadi", 29.0769, 48.0839),
            new City("KW", "jahra", "الجهراء", "Jahra", 29.3375, 47.6581),
    };

    private Cities() {
    }

    public static List<City> of(String country) {
        List<City> out = new ArrayList<>();
        for (City c : ALL) if (c.country.equals(country)) out.add(c);
        return out;
    }

    /** The saved city when it belongs to {@code country}, else the country's first city, else null. */
    public static City find(String country, String id) {
        City first = null;
        for (City c : ALL) {
            if (!c.country.equals(country)) continue;
            if (c.id.equals(id)) return c;
            if (first == null) first = c;
        }
        return first;
    }
}
