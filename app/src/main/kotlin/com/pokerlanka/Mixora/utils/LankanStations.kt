/**
 * Mixora Project (C) 2026
 * Author : Gayan Chinthaka
 * Company: Pokerlanka
 */

package com.pokerlanka.mixora.utils

import com.pokerlanka.mixora.models.RadioStation

/**
 * The Sri Lankan stations of Radio Ceylon (github.com/GayanChinthaka/Radio-Ceylon-Web), with a logo,
 * a language and streams that were tried. The open directory often lacks these, or lists a station
 * several times. Take a new list from src/data/stations.ts there.
 */
object LankanStations {
    const val COUNTRY_CODE = "LK"
    private const val COUNTRY = "Sri Lanka"

    private class Entry(
        val station: RadioStation,
        val language: String,
        /** Names in Sinhala or Tamil, other spellings and the network. */
        val words: List<String>,
        val streams: List<String>,
    )

    /** What the user can type to find [entry], against [name] without spaces and signs. */
    private fun matches(
        entry: Entry,
        name: String,
    ) = name.isNotEmpty() && (entry.words + entry.station.name).any { name in it.lettersAndDigits() }

    /** The stations that belong at the head of the answer to [query]. */
    fun find(query: RadioQuery): List<RadioStation> {
        // The list knows no genres.
        if (query.genre != null) return emptyList()
        val isAskedFor =
            when (query.countryCode) {
                COUNTRY_CODE -> true
                null -> query.name.isNotBlank() || query.language.equals("sinhala", ignoreCase = true)
                else -> false
            }
        if (!isAskedFor) return emptyList()
        val name = query.name.lettersAndDigits()
        return entries
            .filter { query.language == null || it.language.equals(query.language, ignoreCase = true) }
            .filter { query.name.isBlank() || matches(it, name) }
            .map { it.station }
    }

    fun byStream(streamUrl: String): RadioStation? = stationsByStream[streamKey(streamUrl)]

    /** Only for a name from Sri Lanka: other countries have a Gold FM as well. */
    fun byName(name: String): RadioStation? = stationsByName[nameKey(name)]

    private val FillerWords =
        setOf("fm", "radio", "slbc", "sri", "lanka", "srilanka", "live", "online", "station")

    /** "Hiru FM", "HIRU FM 96.1" and "Hiru Radio" are all "hiru". */
    private fun nameKey(name: String) =
        name
            .lowercase()
            .split(Regex("[^\\p{L}\\p{M}\\p{N}]+"))
            .filterNot { word -> word in FillerWords || word.all(Char::isDigit) }
            .joinToString("")

    private fun hosted(logo: String) = "https://radio-ceylon.vercel.app/logos/$logo.webp"

    private fun entry(
        name: String,
        language: String,
        codec: String,
        bitrate: Int,
        logoUrl: String?,
        words: List<String>,
        vararg streams: String,
    ) = Entry(
        station =
            RadioStation(
                streamUrl = streams.first(),
                name = name,
                detail = stationDetail(codec, bitrate, COUNTRY, language),
                iconUrl = logoUrl,
            ),
        language = language,
        words = words,
        streams = streams.asList(),
    )

    private val entries =
        listOf(
            entry(
                "Hiru FM", "Sinhala", "MP3", 128, hosted("hiru-fm"),
                words = listOf("හිරු FM", "hiru"),
                "https://radio.lotustechnologieslk.net:2020/stream/hirufmgarden",
                "https://radio.lotustechnologieslk.net:2020/stream/hirufmgarden/stream/1/",
            ),
            entry(
                "Sirasa FM", "Sinhala", "AAC", 64, hosted("sirasa-fm"),
                words = listOf("සිරස FM", "sirasa", "sirasafm"),
                "https://mbc.thestreamtech.com:8087/stream",
                "https://mbc.thestreamtech.com:8087/index.html",
                "http://live.trusl.com:1170/;",
            ),
            entry(
                "FM Derana", "Sinhala", "MP3", 128, hosted("fm-derana"),
                words = listOf("FM දෙරණ", "derana", "fmderana"),
                "https://cp12.serverse.com/proxy/fmderana/stream",
            ),
            entry(
                "Shaa FM", "Sinhala", "MP3", 128, hosted("shaa-fm"),
                words = listOf("ෂා FM", "shaa", "sha"),
                "https://radio.lotustechnologieslk.net:2020/stream/shaafmgarden/stream/1/",
                "https://radio.lotustechnologieslk.net:2020/stream/shaafmgarden",
            ),
            entry(
                "Neth FM", "Sinhala", "MP3", 128, hosted("neth-fm"),
                words = listOf("නෙත් FM", "neth", "nethfm"),
                "https://cp11.serverse.com/proxy/nethfm/stream",
            ),
            entry(
                "Siyatha FM", "Sinhala", "MP3", 128, hosted("siyatha-fm"),
                words = listOf("සියත FM", "siyatha"),
                "https://srv01.onlineradio.voaplus.com/siyathafm",
                "https://dc02.onlineradio.voaplus.com/siyathafm",
            ),
            entry(
                "Y FM", "Sinhala", "AAC", 64, hosted("y-fm"),
                words = listOf("yfm", "why fm"),
                "https://mbc.thestreamtech.com:7032/stream",
                "https://mbc.thestreamtech.com:7032/",
                "http://live.trusl.com:1180/;",
            ),
            entry(
                "V FM", "Sinhala", "MP3", 192, hosted("v-fm"),
                words = listOf("වී FM", "vfm", "wee fm", "fm lanka"),
                "https://dc1.serverse.com/proxy/fmlanka/stream/1/",
                "http://dc1.serverse.com:7178/stream/1/",
            ),
            entry(
                "Shree FM", "Sinhala", "MP3", 320, hosted("shree-fm"),
                words = listOf("ශ්‍රී FM", "shree", "sri", "shri", "sree"),
                "https://a3.asurahosting.com/listen/shreefm/radio.mp3",
            ),
            entry(
                "Rhythm FM", "Sinhala", "MP3", 128, hosted("rhythm-fm"),
                words = listOf("රිදම් FM", "rhythm", "ridam", "rithm", "ridim"),
                "https://dc02.onlineradio.voaplus.com/rhythmfm",
                "https://srv01.onlineradio.voaplus.com/rhythmfm",
            ),
            entry(
                "Ran FM", "Sinhala", "MP3", 320, hosted("ran-fm"),
                words = listOf("රන් FM", "ran", "ranfm"),
                "https://a3.asurahosting.com/listen/ranfm/radio.mp3",
            ),
            entry(
                "Lakhanda", "Sinhala", "MP3", 128, hosted("lakhanda"),
                words = listOf("ලක්හඬ", "lakhada", "lakhanda", "itn"),
                "https://cp12.serverse.com/proxy/itnfm?mp=/stream",
                "https://cp12.serverse.com/proxy/itnfm/stream",
            ),
            entry(
                "Swadeshiya Sewaya", "Sinhala", "MP3", 128, hosted("swadeshiya-sewaya"),
                words = listOf("ස්වදේශීය සේවය", "swadeshiya", "swadesiya", "national service", "slbc"),
                "https://stream.zeno.fm/yrmzpgy33d0uv",
                "http://220.247.227.6:8000/Snsstream",
            ),
            entry(
                "Velenda Sewaya", "Sinhala", "MP3", 128, hosted("velenda-sewaya"),
                words = listOf("වෙළඳ සේවය", "welada", "velenda", "weladasewaya", "commercial service", "slbc"),
                "https://stream.zeno.fm/fkq6fvc43d0uv.aac",
                "https://stream.zeno.fm/fkq6fvc43d0uv",
                "http://220.247.227.6:8000/Scomstream",
            ),
            entry(
                "City FM", "Sinhala", "MP3", 128, hosted("city-fm"),
                words = listOf("සිටි FM", "city", "slbc"),
                "https://stream.zeno.fm/53g2h8033d0uv",
                "http://220.247.227.20:8000/citystream",
            ),
            entry(
                "Kandurata FM", "Sinhala", "MP3", 128, hosted("kandurata-fm"),
                words = listOf("කඳුරට සේවය", "kandurata", "kandy", "slbc"),
                "https://stream.zeno.fm/ncrf3ma43d0uv",
                "http://220.247.227.20:8000/kandystream",
            ),
            entry(
                "Rajarata Sewaya", "Sinhala", "MP3", 128, hosted("rajarata-sewaya"),
                words = listOf("රජරට සේවය", "rajarata", "anuradhapura", "slbc"),
                "https://stream.zeno.fm/dxes3p233d0uv",
                "http://220.247.227.20:8000/rajaratastream",
            ),
            entry(
                "Ruhunu Sewaya", "Sinhala", "MP3", 128, hosted("ruhunu-sewaya"),
                words = listOf("රුහුණු සේවය", "ruhunu", "ruhuna", "matara", "slbc"),
                "https://stream.zeno.fm/4b459vb43d0uv",
                "http://220.247.227.20:8000/ruhunustream",
            ),
            entry(
                "Lakviru", "Sinhala", "MP3", 192, hosted("lakviru"),
                words = listOf("ලක්විරු", "lakviru"),
                "https://cp11.serverse.com/proxy/kqxjpewq/stream",
                "http://cp11.serverse.com:7643/stream",
            ),
            entry(
                "Kothmale FM", "Sinhala", "AAC", 128, hosted("kothmale-fm"),
                words = listOf("කොත්මලේ FM", "kothmale", "kotmale", "community radio"),
                "https://s11.myradiostream.com:25116/listen.mp3",
            ),
            entry(
                "Radio Plus", "Sinhala", "MP3", 320, hosted("radio-plus"),
                words = listOf("රේඩියෝ ප්ලස්", "radio plus", "radioplus"),
                "https://altair.streamerr.co/stream/8036",
            ),
            entry(
                "Parani Gee Radio", "Sinhala", "MP3", 128, hosted("parani-gee"),
                words = listOf("පැරණි ගී", "parani", "parani gee", "oldies", "classic sinhala"),
                "http://151.80.42.191:8288/stream",
            ),
            entry(
                "Hadawatha FM", "Sinhala", "MP3", 128, hosted("hadawatha-fm"),
                words = listOf("හදවත FM", "hadawatha", "heart"),
                "https://radio-station.hadawatha.lk/listen/hadawatha-fm/radio.mp3",
            ),
            entry(
                "Jothi FM", "Sinhala", "MP3", 128, hosted("jothi-fm"),
                words = listOf("ජෝති FM", "jothi", "jothipala", "classics"),
                "https://radio-station.hadawatha.lk/listen/jothi-fm/radio.mp3",
            ),
            entry(
                "Prince FM", "Sinhala", "MP3", 128, hosted("prince-fm"),
                words = listOf("ප්‍රින්ස් FM", "prince", "prince udaya priyantha", "old songs"),
                "https://radio-station.widhura.lk/listen/prince-fm/radio.mp3",
            ),
            entry(
                "Tikiri Radio", "Sinhala", "MP3", 128, hosted("tikiri-radio"),
                words = listOf("ටිකිරි රේඩියෝ", "tikiri", "kids"),
                "https://radio-station.widhura.lk/listen/tikiri-radio/radio.mp3",
            ),
            entry(
                "Sun FM", "English", "MP3", 128, hosted("sun-fm"),
                words = listOf("sun", "sunfm"),
                "https://radio.lotustechnologieslk.net:2020/stream/sunfmgarden",
            ),
            entry(
                "Gold FM", "English", "MP3", 96, hosted("gold-fm"),
                words = listOf("gold", "goldfm"),
                "https://radio.lotustechnologieslk.net:2020/stream/goldfmgarden",
                "https://radio.lotustechnologieslk.net:8000/;",
            ),
            entry(
                "Yes FM", "English", "AAC", 64, hosted("yes-fm"),
                words = listOf("yes", "yesfm"),
                "https://mbc.thestreamtech.com:7056/stream",
                "https://mbc.thestreamtech.com:7056/index.html",
                "http://live.trusl.com:1150/;",
            ),
            entry(
                "Kiss FM", "English", "MP3", 128, hosted("kiss-fm"),
                words = listOf("kiss", "kissfm"),
                "https://srv02.onlineradio.voaplus.com/kissfm",
                "https://srv01.onlineradio.voaplus.com/kissfm",
                "https://dc02.onlineradio.voaplus.com/kissfm",
            ),
            entry(
                "E FM", "English", "MP3", 320, hosted("e-fm"),
                words = listOf("efm", "e fm"),
                "https://a3.asurahosting.com/listen/efm/radio.mp3",
            ),
            entry(
                "Legends 96.6", "English", "AAC", 64, hosted("legends-fm"),
                words = listOf("legends", "legend"),
                "https://mbc.thestreamtech.com:8585/stream",
                "https://mbc.thestreamtech.com:8585/",
            ),
            entry(
                "Real Radio", "English", "MP3", 128, hosted("real-radio"),
                words = listOf("real", "real fm"),
                "https://dc02.onlineradio.voaplus.com/realfm",
                "https://srv02.onlineradio.voaplus.com/realfm",
            ),
            entry(
                "Lite 87.8", "English", "MP3", 128, hosted("lite-fm"),
                words = listOf("lite", "light fm", "lite fm"),
                "https://srv01.onlineradio.voaplus.com/lite878",
                "https://dc02.onlineradio.voaplus.com/lite878",
            ),
            entry(
                "Radio Sri Lanka", "English", "MP3", 128, hosted("radio-sri-lanka"),
                words = listOf("රේඩියෝ ශ්‍රී ලංකා", "rsl", "english service", "slbc"),
                "http://220.247.227.20:8000/RSLstream",
            ),
            entry(
                "FOX 91.4 FM", "English", "MP3", 128, null,
                words = listOf("fox", "fox914"),
                "http://142.132.250.174:7673/stream",
            ),
            entry(
                "Youth FM", "English", "AAC", 128, hosted("youth-fm"),
                words = listOf("youth", "vbn"),
                "https://ec6.yesstreaming.net:1920/stream",
            ),
            entry(
                "Sooriyan FM", "Tamil", "MP3", 128, hosted("sooriyan-fm"),
                words = listOf("සූරියන් FM", "சூரியன் FM", "sooriyan", "suriyan", "sooriyanfm"),
                "https://radio.lotustechnologieslk.net:2020/stream/sooriyanfmgarden",
                "https://radio.lotustechnologieslk.net:8006/;stream.mp3",
            ),
            entry(
                "Shakthi FM", "Tamil", "AAC", 64, hosted("shakthi-fm"),
                words = listOf("ශක්ති FM", "சக்தி FM", "shakthi", "sakthi", "shakti"),
                "https://mbc.thestreamtech.com:8086/stream",
                "https://mbc.thestreamtech.com:8086/index.html",
            ),
            entry(
                "Vasantham FM", "Tamil", "MP3", 128, hosted("vasantham-fm"),
                words = listOf("වසන්තම් FM", "வசந்தம் FM", "vasantham", "wasantham", "itn"),
                "https://cp12.serverse.com/proxy/vasanthamfm?mp=/stream",
            ),
            entry(
                "Star FM", "Tamil", "MP3", 320, hosted("star-fm"),
                words = listOf("ස්ටාර් FM", "ஸ்டார் FM", "star", "starfm"),
                "https://stream.starfm.lk:12025/stream",
                "http://stream.starfm.lk:12025/stream",
            ),
            entry(
                "Tamil National Service", "Tamil", "MP3", 128, null,
                words = listOf("දෙමළ ජාතික සේවය", "தமிழ் தேசிய சேவை", "tamil service", "slbc"),
                "https://stream.zeno.fm/xekhrn4zetzuv",
                "http://220.247.227.6:8000/Tnsstream",
            ),
            entry(
                "Thendral FM", "Tamil", "MP3", 128, hosted("thendral-fm"),
                words = listOf("தென்றல் FM", "thendral", "tendral", "slbc"),
                "http://220.247.227.20:8000/Threndralstream",
            ),
            entry(
                "Isai FM", "Tamil", "MP3", 96, hosted("isai-fm"),
                words = listOf("இசை FM", "isai", "tamilocean"),
                "https://stream.tamilocean.com/isailive/",
            ),
            entry(
                "Lankasri FM", "Tamil", "MP3", 128, hosted("lankasri-fm"),
                words = listOf("லங்காஸ்ரீ FM", "lankasri"),
                "http://media2.lankasri.fm/;stream.mp3",
            ),
            entry(
                "Rangiri Sri Lanka", "Sinhala", "MP3", 128, hosted("rangiri"),
                words = listOf("රංගිරි ශ්‍රී ලංකා", "rangiri", "dambulla", "dambulu"),
                "https://rangiri.radioca.st/stream",
                "https://rangiri.radioca.st/stream?type=http&nocache=112730",
                "https://stream.zeno.fm/hwafmr3f4p8uv",
            ),
            entry(
                "The Buddhist Radio", "Sinhala", "MP3", 32, hosted("buddhist-radio"),
                words = listOf("බෞද්ධයා ගුවන්විදුලිය", "buddhist", "buddist", "the buddhist", "the buddist", "bauddhaya", "baudhaya", "pirith"),
                "http://uk14freenew.listen2myradio.com:20718/;",
            ),
            entry(
                "DhamSak Radio", "Sinhala", "MP3", 128, hosted("dhamsak-radio"),
                words = listOf("දම්සක් Radio", "dhamsak", "damsak", "bana", "dhamma", "pirith"),
                "https://radio-station.widhura.lk/listen/dhamsak-radio/radio.mp3",
            ),
            entry(
                "Muslim Vanoli", "Tamil", "MP3", 320, hosted("muslim-vanoli"),
                words = listOf("முஸ்லிம் வானொலி", "muslim", "vanoli"),
                "https://stream.muslimvanoli.com:1035/stream",
            ),
            entry(
                "Pirai FM", "Tamil", "MP3", 128, null,
                words = listOf("பிறை FM", "pirai", "muslim service", "slbc"),
                "http://220.247.234.207:8000/piraistream",
            ),
        )

    private val stationsByStream =
        entries.flatMap { entry -> entry.streams.map { streamKey(it) to entry.station } }.toMap()

    private val stationsByName =
        entries.associate { nameKey(it.station.name) to it.station }.filterKeys { it.isNotEmpty() }
}
