package com.example.data

import com.example.R

/**
 * Free bundled playlist enabled by default so TV+ opens instantaneously with zero network wait.
 * Uses public open-source / broadcaster HTTPS streams and NO bundled channel logo pack.
 */
object BundledPlaylist {

    const val PLAYLIST_ID = "bundled_free"

    /**
     * Where the free playlist is fetched from, in order. GitHub Pages (iptv-org.github.io) is
     * blocked or unreliable on some networks, so the app asks a CDN copy of our own weekly
     * snapshot first, then raw.githubusercontent, then the original Pages file.
     */
    val mirrors: List<String> = listOf(
        "https://cdn.jsdelivr.net/gh/menazaki60-creator/tvplus-build@main/docs/free.m3u",
        "https://raw.githubusercontent.com/menazaki60-creator/tvplus-build/main/docs/free.m3u",
        "https://iptv-org.github.io/iptv/index.m3u",
    )

    /**
     * Manifests for the guide built for this playlist, in the same order as the playlist mirrors.
     *
     * The guide and its index are never fetched by a fixed name. A CDN caches the two files
     * independently, so a fixed pair can be served from two different moments and the app ends up
     * with one build's guide beside another build's index. The manifest names the current build's
     * files by content hash, so a stale cache can only ever hand back the previous complete pair.
     *
     * The shape is deliberately generic: any guide published this way (a different playlist, a
     * different provider, a hand-built one) is consumed by pointing this at its manifest. Nothing
     * else in the app knows the file names.
     */
    // Order matters here, and it is the opposite of the playlist's. The manifest is a few hundred
    // bytes whose whole job is to change, so it must never be the cached copy: on 30 Dec jsDelivr
    // was still serving the previous manifest twenty minutes after the commit that replaced it,
    // which is hours of him reading a guide that no longer matched the file behind it. Raw serves
    // the commit immediately, so raw answers first and the CDN is only the fallback. The guide the
    // manifest names is content-addressed and immutable, which is exactly what a CDN should cache.
    val epgManifests: List<String> = listOf(
        "https://raw.githubusercontent.com/menazaki60-creator/tvplus-build/main/docs/epg.json",
        "https://cdn.jsdelivr.net/gh/menazaki60-creator/tvplus-build@main/docs/epg.json",
    )

    /**
     * The provider's own guide, by fixed name. Only used when no manifest answers, and only as a
     * fallback: it covers the provider's American channels, not his, so it is not what he should
     * be reading. Nothing new is published under these names.
     */
    val providerGuideMirrors: List<String> = listOf(
        "https://cdn.jsdelivr.net/gh/menazaki60-creator/tvplus-build@main/docs/free-guide.tsv.gz",
        "https://raw.githubusercontent.com/menazaki60-creator/tvplus-build/main/docs/free-guide.tsv.gz",
    )

    @Volatile
    private var resolvedGuide: Pair<Long, List<String>>? = null

    /**
     * The guide URLs to read, resolved from our own manifest.
     *
     * The manifest names the current build of the guide by content hash, and the guide sits beside
     * it in the same directory. A fixed file name is never used for it: a CDN caches files
     * independently, and a fixed name is what let one build's guide be paired with another build's
     * index. If no manifest answers, the provider's own guide is used exactly as before and one
     * log line says so.
     *
     * Called only from IO threads (the guide fetch), and the answer is held for ten minutes so a
     * cold start costs one small request rather than one per draw.
     */
    val guideMirrors: List<String>
        get() {
            val cached = resolvedGuide
            if (cached != null && System.currentTimeMillis() - cached.first < 10 * 60 * 1000L) {
                return cached.second
            }
            for (manifestUrl in epgManifests) {
                // The cache-buster goes on the manifest request only. A CDN, or a proxy in front of
                // one, may ignore Cache-Control; a URL it has never seen cannot be served from its
                // cache. The guide URL the manifest names stays clean, because it is named by
                // content hash and must stay stable for that cache to be worth anything.
                val manifestRequest = manifestUrl + "?t=" + System.currentTimeMillis()
                val resolved = runCatching {
                    val connection = java.net.URL(manifestRequest).openConnection()
                    connection.connectTimeout = 4_000
                    connection.readTimeout = 4_000
                    connection.setRequestProperty("Cache-Control", "no-cache")
                    val text = connection.getInputStream().bufferedReader().use { it.readText() }
                    val name = org.json.JSONObject(text).optString("guide").trim()
                    // Joined to the clean manifest URL, never to the busted one.
                    if (name.isEmpty()) null else manifestUrl.substringBeforeLast('/') + "/" + name
                }.getOrNull()
                if (resolved != null) {
                    android.util.Log.i(
                        "TVPERF",
                        "epg manifest host=${manifestUrl.substringAfter("//").substringBefore('/')} " +
                            "file=${resolved.substringAfterLast('/')}",
                    )
                    val fresh = System.currentTimeMillis() to listOf(resolved)
                    resolvedGuide = fresh
                    return fresh.second
                }
            }
            android.util.Log.i("TVPERF", "epg manifest none answered, falling back to the provider guide")
            return providerGuideMirrors
        }

    val defaultSource = PlaylistSource(
        id = PLAYLIST_ID,
        name = "TV+ Free Live",
        type = PlaylistType.BUNDLED,
        url = mirrors.first(),
        enabled = true,
        isDefault = true,
        channelCount = 10,
        lastUpdatedMs = System.currentTimeMillis(),
    )

    val channels: List<Channel> = listOf(
        Channel(
            id = "ch_001",
            number = 1,
            rawName = "Al Jazeera English",
            group = "News",
            streamUrl = "https://live-hls-apps-aje-fa.getaj.net/AJE/index.m3u8",
            resolution = "1080p",
            frameRate = "50fps",
            audioSpec = "Stereo",
            rating = "TV-PG",
            thumbnailRes = 0,
            tvgId = "aljazeeraenglish",
        ),
        Channel(
            id = "ch_002",
            number = 2,
            rawName = "ABC News Live",
            group = "News",
            streamUrl = "https://abcnews-livestreams.akamaized.net/out/v1/42a9b78d0a1f4b6599bbdfb1ae512bc4/abcn-live-01-cmaf-manifest/abcn-live-01-index.m3u8",
            resolution = "1080p",
            frameRate = "60fps",
            audioSpec = "Stereo",
            rating = "TV-PG",
            thumbnailRes = 0,
            tvgId = "abcnewslive",
        ),
        Channel(
            id = "ch_003",
            number = 3,
            rawName = "DW English",
            group = "News",
            streamUrl = "https://amg01644-amg01644c1-amgplt0343.playout.now3.amagi.tv/ts-eu-w1-n2/playlist/amg01644-amg01644c1-amgplt0343/playlist.m3u8",
            resolution = "1080p",
            frameRate = "50fps",
            audioSpec = "Stereo",
            rating = "TV-PG",
            thumbnailRes = 0,
            tvgId = "dwenglish",
        ),
        Channel(
            id = "ch_004",
            number = 4,
            rawName = "France 24 English",
            group = "News",
            streamUrl = "https://france24.lls.pbs.org/index.m3u8",
            resolution = "1080p",
            frameRate = "50fps",
            audioSpec = "Stereo",
            rating = "TV-PG",
            thumbnailRes = 0,
            tvgId = "france24english",
        ),
        Channel(
            id = "ch_005",
            number = 5,
            rawName = "Red Bull TV",
            group = "Sports",
            streamUrl = "https://3ea22335.wurl.com/master/f36d25e7e52f1ba8d7e56eb859c636563214f541/UmFrdXRlblRWLWdiX1JlZEJ1bGxUVl9ITFM/playlist.m3u8",
            resolution = "1080p",
            frameRate = "60fps",
            audioSpec = "Dolby 5.1",
            rating = "TV-PG",
            thumbnailRes = 0,
            tvgId = "redbulltv",
        ),
        Channel(
            id = "ch_006",
            number = 6,
            rawName = "beIN SPORTS XTRA",
            group = "Sports",
            streamUrl = "https://bein-xtra-bein.amagi.tv/playlist.m3u8",
            resolution = "1080p",
            frameRate = "60fps",
            audioSpec = "Dolby 5.1",
            rating = "TV-G",
            thumbnailRes = 0,
            tvgId = "beinsportsxtra",
        ),
        Channel(
            id = "ch_007",
            number = 7,
            rawName = "PBS Kids",
            group = "Kids",
            streamUrl = "https://livestream.pbskids.org/out/v1/14507d931bbe48a69287e4850e53443c/est.m3u8",
            resolution = "720p",
            frameRate = "30fps",
            audioSpec = "Stereo",
            rating = "TV-Y",
            thumbnailRes = 0,
            tvgId = "pbskids",
        ),
        Channel(
            id = "ch_008",
            number = 8,
            rawName = "Tastemade",
            group = "Entertainment",
            streamUrl = "https://rakutenaa-tm-intl-aus-rakuten-eu-n1gtg.amagi.tv/playlist/rakutenAA-tm-intl-aus-rakuten-eu/playlist.m3u8",
            resolution = "1080p",
            frameRate = "60fps",
            audioSpec = "Dolby 5.1",
            rating = "TV-G",
            thumbnailRes = 0,
            tvgId = "tastemade",
        ),
        Channel(
            id = "ch_009",
            number = 9,
            rawName = "Arirang TV",
            group = "Entertainment",
            streamUrl = "https://amdlive-ch04-ctnd-com.akamaized.net/arirang_4ch/smil:arirang_4ch.smil/playlist.m3u8",
            resolution = "1080p",
            frameRate = "60fps",
            audioSpec = "Stereo",
            rating = "TV-G",
            thumbnailRes = 0,
            tvgId = "arirangtv",
        ),
        Channel(
            id = "ch_010",
            number = 10,
            rawName = "Classic Movies Channel",
            group = "Movies",
            streamUrl = "https://jmp2.uk/plu-561c5b0dada51f8004c4d855.m3u8",
            resolution = "720p",
            frameRate = "24fps",
            audioSpec = "Stereo",
            rating = "TV-PG",
            thumbnailRes = 0,
            tvgId = "classicmovies",
        ),
    )

    /**
     * Generates a rich EPG schedule anchored cleanly around [anchorMs] (current time rounded
     * down to the half-hour) so the glowing vertical now-line intersects live programmes right away.
     */
    fun generateLocalEpg(anchorMs: Long = System.currentTimeMillis()): List<Programme> {
        val halfHour = 30L * 60_000L
        val slotBase = (anchorMs / halfHour) * halfHour - (halfHour * 2) // 1 hour before now

        fun p(
            channelRaw: String,
            idx: Int,
            startOffsetMin: Long,
            durationMin: Long,
            title: String,
            desc: String,
            rating: String = "TV-PG",
            audio: String = "Dolby 5.1",
        ): Programme {
            val start = slotBase + startOffsetMin * 60_000L
            return Programme(
                id = "epg_${NameCleaner.epgMatchKey(channelRaw)}_$idx",
                channelMatchKey = NameCleaner.epgMatchKey(channelRaw),
                title = title,
                description = desc,
                startMs = start,
                endMs = start + durationMin * 60_000L,
                rating = rating,
                audioSpec = audio,
            )
        }

        return listOf(
            // 1. Al Jazeera English
            p("Al Jazeera English", 1, 60, 60, "Inside Story", "Daily analysis of the top international news stories with expert guests.", "TV-PG", "Stereo"),
            p("Al Jazeera English", 2, 120, 150, "NewsHour", "Comprehensive global headlines, live bureau reports, and studio interviews.", "TV-PG", "Stereo"),
            p("Al Jazeera English", 3, 270, 90, "The Listening Post", "Examining media coverage, journalism ethics, and narratives around the globe.", "TV-PG", "Stereo"),
            p("Al Jazeera English", 4, 360, 60, "Witness", "Observational documentary portraits told through personal stories.", "TV-PG", "Stereo"),
            p("Al Jazeera English", 5, 420, 60, "Fault Lines", "Investigative documentary reporting from across the Americas.", "TV-PG", "Stereo"),
            p("Al Jazeera English", 6, 480, 60, "101 East", "In-depth current affairs journalism across the Asia-Pacific region.", "TV-PG", "Stereo"),
            p("Al Jazeera English", 7, 540, 60, "Counting the Cost", "Weekly look at the global economy, trade, and financial markets.", "TV-PG", "Stereo"),

            // 2. ABC News Live
            p("ABC News Live", 1, 30, 150, "ABC News Live Prime", "Anchor-led evening news with live correspondents and deep-dive explainers.", "TV-PG", "Stereo"),
            p("ABC News Live", 2, 180, 60, "World News Tonight", "Top national and international stories from ABC News.", "TV-PG", "Stereo"),
            p("ABC News Live", 3, 240, 90, "Nightline", "Late-night investigative journalism and cultural profiles.", "TV-PG", "Stereo"),
            p("ABC News Live", 4, 330, 60, "GMA3: What You Need to Know", "Afternoon news briefing, consumer advice, and feature interviews.", "TV-PG", "Stereo"),
            p("ABC News Live", 5, 390, 60, "This Week", "Sunday political roundtables and interviews with key newsmakers.", "TV-PG", "Stereo"),
            p("ABC News Live", 6, 450, 60, "20/20 Special Report", "Feature-length investigative reporting and true crime documentaries.", "TV-14", "Stereo"),
            p("ABC News Live", 7, 510, 60, "ABC News Overnight", "Rolling breaking headlines and weather updates across North America.", "TV-PG", "Stereo"),

            // 3. DW English
            p("DW English", 1, 60, 30, "DW News", "International headlines and European perspectives from Berlin.", "TV-PG", "Stereo"),
            p("DW English", 2, 90, 60, "Conflict Zone", "Hard-hitting political interviews on global security and diplomacy.", "TV-PG", "Stereo"),
            p("DW English", 3, 150, 60, "To the Point", "Live debate on Europe's pressing political and economic debates.", "TV-PG", "Stereo"),
            p("DW English", 4, 210, 60, "Global 3000", "Reports on globalization, trade, and human stories across continents.", "TV-PG", "Stereo"),
            p("DW English", 5, 270, 60, "Euromaxx", "Lifestyle, culture, arts, and travel highlights across Europe.", "TV-G", "Stereo"),
            p("DW English", 6, 330, 60, "Focus on Europe", "Weekly magazine exploring social change across European communities.", "TV-PG", "Stereo"),
            p("DW English", 7, 390, 60, "DW Documentary", "Long-form investigative documentaries on science, society, and history.", "TV-PG", "Stereo"),

            // 4. France 24 English
            p("France 24 English", 1, 30, 60, "France 24 World News", "Live international news bulletin and analysis from Paris.", "TV-PG", "Stereo"),
            p("France 24 English", 2, 90, 60, "The Debate", "Panelists clash over today's biggest geopolitical headlines.", "TV-PG", "Stereo"),
            p("France 24 English", 3, 150, 60, "Perspectives", "International correspondents unpack regional developments.", "TV-PG", "Stereo"),
            p("France 24 English", 4, 210, 60, "France 24 Business", "European markets, tech briefings, and corporate news.", "TV-PG", "Stereo"),
            p("France 24 English", 5, 270, 60, "Focus", "Short on-the-ground feature reports from around the world.", "TV-PG", "Stereo"),
            p("France 24 English", 6, 330, 60, "Encore", "Arts, cinema, and cultural interviews from Paris and abroad.", "TV-G", "Stereo"),
            p("France 24 English", 7, 390, 60, "Reporters", "Original field dispatches from France 24 correspondents.", "TV-PG", "Stereo"),

            // 5. Red Bull TV
            p("Red Bull TV", 1, 60, 60, "Red Bull Cliff Diving", "World Series athletes dive from 27-meter coastal cliffs.", "TV-PG", "Dolby 5.1"),
            p("Red Bull TV", 2, 120, 30, "Red Bull Rampage Recap", "Freeride mountain bikers tackle Utah's steepest sandstone ridges.", "TV-PG", "Dolby 5.1"),
            p("Red Bull TV", 3, 150, 90, "UCI MTB World Cup", "High-speed downhill and cross-country racing highlights.", "TV-G", "Dolby 5.1"),
            p("Red Bull TV", 4, 240, 60, "Drift Masters", "Europe's premier precision drifting championship.", "TV-PG", "Dolby 5.1"),
            p("Red Bull TV", 5, 300, 60, "Hard Enduro Chronicles", "Riders conquer extreme off-road alpine terrain.", "TV-PG", "Dolby 5.1"),
            p("Red Bull TV", 6, 360, 60, "Red Bull Air Race", "Pilots navigate low-altitude aerial slalom gates.", "TV-G", "Dolby 5.1"),
            p("Red Bull TV", 7, 420, 60, "X-Alps Highlights", "Hike-and-fly athletes race across the European Alps.", "TV-G", "Dolby 5.1"),

            // 6. beIN SPORTS XTRA
            p("beIN SPORTS XTRA", 1, 60, 60, "LaLiga Weekly Highlights", "Every goal and tactical breakdown from Spain's top flight.", "TV-G", "Dolby 5.1"),
            p("beIN SPORTS XTRA", 2, 120, 60, "Ligue 1 Matchday Extra", "Extended match action and post-game studio analysis.", "TV-G", "Dolby 5.1"),
            p("beIN SPORTS XTRA", 3, 180, 60, "Padel Pro Tour", "Championship court coverage from the international padel circuit.", "TV-G", "Dolby 5.1"),
            p("beIN SPORTS XTRA", 4, 240, 60, "Total Football", "Weekend roundups across European and South American leagues.", "TV-G", "Dolby 5.1"),
            p("beIN SPORTS XTRA", 5, 300, 60, "Copa Libertadores Replay", "Classic knockout clashes from South America's premier tournament.", "TV-G", "Dolby 5.1"),
            p("beIN SPORTS XTRA", 6, 360, 60, "World Athletics Review", "Sprint, hurdle, and distance finals from the track.", "TV-G", "Dolby 5.1"),
            p("beIN SPORTS XTRA", 7, 420, 60, "Motorsports Extra", "Endurance and rally highlights from circuits worldwide.", "TV-G", "Dolby 5.1"),

            // 7. PBS Kids
            p("PBS Kids", 1, 30, 170, "Wild Kratts", "Chris and Martin Kratt explore amazing animal superpowers.", "TV-Y", "Stereo"),
            p("PBS Kids", 2, 200, 120, "Curious George", "George's playful curiosity leads to fun problem-solving adventures.", "TV-Y", "Stereo"),
            p("PBS Kids", 3, 320, 60, "Daniel Tiger's Neighborhood", "Everyday social-emotional lessons with Daniel and friends.", "TV-Y", "Stereo"),
            p("PBS Kids", 4, 380, 60, "Arthur", "Classic everyday adventures with Arthur Read and Elwood City friends.", "TV-Y7", "Stereo"),
            p("PBS Kids", 5, 440, 60, "Sesame Street", "Early learning, music, and laughter on Sesame Street.", "TV-Y", "Stereo"),
            p("PBS Kids", 6, 500, 60, "Molly of Denali", "Molly explores Alaska's outdoors and community traditions.", "TV-Y", "Stereo"),
            p("PBS Kids", 7, 560, 60, "Odd Squad", "Young agents use math to solve strange occurrences.", "TV-Y7", "Stereo"),

            // 8. Tastemade
            p("Tastemade", 1, 30, 120, "Street Food Around the World", "Discovering iconic night-market dishes and family-run stalls.", "TV-G", "Dolby 5.1"),
            p("Tastemade", 2, 150, 120, "The Grill Iron", "Regional pitmasters share open-fire smoking techniques.", "TV-G", "Dolby 5.1"),
            p("Tastemade", 3, 270, 60, "Make This Tonight", "Fast weeknight dinner recipes built with fresh seasonal ingredients.", "TV-G", "Dolby 5.1"),
            p("Tastemade", 4, 330, 60, "Tiny Kitchen", "Miniature culinary creations cooked in a working tiny kitchen.", "TV-G", "Dolby 5.1"),
            p("Tastemade", 5, 390, 60, "Struggle Meals", "Chef Frankie crafts delicious dishes on a tight budget.", "TV-G", "Dolby 5.1"),
            p("Tastemade", 6, 450, 60, "Weekend Travel", "Food-focused itineraries across coastal towns and culinary capitals.", "TV-G", "Dolby 5.1"),
            p("Tastemade", 7, 510, 60, "All Up In My Grill", "Bold marinades, seared steaks, and backyard entertaining.", "TV-G", "Dolby 5.1"),

            // 9. Arirang TV
            p("Arirang TV", 1, 30, 120, "Simply K-Pop", "Live studio performances from leading Korean pop artists.", "TV-G", "Stereo"),
            p("Arirang TV", 2, 150, 90, "Arirang News", "Daily news, tech, and diplomacy coverage from Seoul.", "TV-G", "Stereo"),
            p("Arirang TV", 3, 240, 60, "Showbiz Korea", "Behind-the-scenes interviews with film, drama, and music stars.", "TV-G", "Stereo"),
            p("Arirang TV", 4, 300, 60, "Heart to Heart", "In-depth studio conversations with leaders and creators in Korea.", "TV-G", "Stereo"),
            p("Arirang TV", 5, 360, 60, "Korea Top 10", "Countdown of trending Korean culture, cuisine, and destinations.", "TV-G", "Stereo"),
            p("Arirang TV", 6, 420, 60, "After School Club", "Interactive K-Pop variety show connecting artists with global fans.", "TV-G", "Stereo"),
            p("Arirang TV", 7, 480, 60, "K-Culture Inside", "Exploring Korean design, architecture, and heritage crafts.", "TV-G", "Stereo"),

            // 10. Classic Movies Channel
            p("Classic Movies Channel", 1, 60, 60, "The 39 Steps (1935)", "Alfred Hitchcock's fast-paced espionage thriller across Scotland.", "TV-PG", "Stereo"),
            p("Classic Movies Channel", 2, 120, 60, "His Girl Friday (1940)", "Rapid-fire screwball newspaper comedy starring Cary Grant.", "TV-PG", "Stereo"),
            p("Classic Movies Channel", 3, 180, 60, "Charade (1963)", "Mystery and romance unfold across Paris with Audrey Hepburn.", "TV-PG", "Stereo"),
            p("Classic Movies Channel", 4, 240, 90, "Sherlock Jr. & Shorts", "Silent-era physical comedy classics remastered.", "TV-G", "Stereo"),
            p("Classic Movies Channel", 5, 330, 90, "A Star Is Born (1937)", "Technicolor Hollywood drama following an aspiring actress's rise.", "TV-PG", "Stereo"),
            p("Classic Movies Channel", 6, 420, 90, "Metropolis Restored", "Fritz Lang's landmark 1927 sci-fi masterwork.", "TV-PG", "Stereo"),
            p("Classic Movies Channel", 7, 510, 90, "The Stranger (1946)", "A federal investigator tracks a fugitive to a quiet New England town.", "TV-PG", "Stereo"),
        )
    }

    val movies: List<VodItem> = listOf(
        VodItem(
            id = "mov_horizon",
            title = "Horizon Beyond",
            isSeries = false,
            genres = listOf("Sci-Fi", "Drama"),
            runtime = "2h 15m",
            year = 2026,
            rating = 8.4,
            audioSpec = "Dolby Atmos",
            qualityBadge = "4K HDR",
            description = "On the rim of an obsidian ring-world, a lone surveyor intercepts a signal older than Earth itself.",
            streamUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/TearsOfSteel.mp4",
            posterRes = 0,
            heroRes = R.drawable.img_hero_solaris,
            isTrending = true,
        ),
        VodItem(
            id = "mov_neon_drift",
            title = "Neon Drift",
            isSeries = false,
            genres = listOf("Action", "Sci-Fi"),
            runtime = "1h 58m",
            year = 2025,
            rating = 7.9,
            audioSpec = "Dolby 5.1",
            qualityBadge = "4K HDR",
            description = "A former circuit driver takes one final midnight run across rain-drenched Tokyo expressways.",
            streamUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerBlazes.mp4",
            posterRes = 0,
            heroRes = R.drawable.img_card_neon_drift,
            isTrending = true,
        ),
        VodItem(
            id = "mov_abyssal",
            title = "Abyssal Deep",
            isSeries = false,
            genres = listOf("Drama", "Documentary"),
            runtime = "1h 44m",
            year = 2026,
            rating = 8.7,
            audioSpec = "Dolby Atmos",
            qualityBadge = "4K HDR",
            description = "Follow oceanographers into uncharted sapphire trenches lit by gliding mantas and living coral.",
            streamUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ElephantsDream.mp4",
            posterRes = 0,
            heroRes = R.drawable.img_card_abyssal_deep,
        ),
        VodItem(
            id = "mov_highland",
            title = "The Lighthouse Keeper",
            isSeries = false,
            genres = listOf("Drama"),
            runtime = "2h 04m",
            year = 2025,
            rating = 8.1,
            audioSpec = "Dolby 5.1",
            qualityBadge = "4K HDR",
            description = "During a relentless Scottish winter, a solitary keeper uncovers messages washed ashore from decades past.",
            streamUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/Sintel.mp4",
            posterRes = 0,
            heroRes = R.drawable.img_card_highland_echo,
        ),
        VodItem(
            id = "mov_bunny",
            title = "Big Buck Bunny",
            isSeries = false,
            genres = listOf("Action", "Animation"),
            runtime = "10m",
            year = 2024,
            rating = 7.6,
            audioSpec = "Stereo",
            qualityBadge = "1080p",
            description = "Blender Foundation's classic sunlit meadow comedy remastered for big-screen playback.",
            streamUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4",
            posterRes = 0,
            heroRes = R.drawable.img_card_highland_echo,
        ),
        VodItem(
            id = "mov_arctic_signal",
            title = "Arctic Signal",
            isSeries = false,
            genres = listOf("Sci-Fi", "Action"),
            runtime = "2h 08m",
            year = 2026,
            rating = 8.2,
            audioSpec = "Dolby Atmos",
            qualityBadge = "4K HDR",
            description = "Researchers at a Svalbard listening outpost decode a rhythmic pulse echoing beneath the ice shelf.",
            streamUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/Sintel.mp4",
            posterRes = 0,
            heroRes = R.drawable.img_card_neon_drift,
        ),
        VodItem(
            id = "mov_red_meridian",
            title = "Red Meridian",
            isSeries = false,
            genres = listOf("Action", "Drama"),
            runtime = "2h 01m",
            year = 2025,
            rating = 8.0,
            audioSpec = "Dolby 5.1",
            qualityBadge = "4K HDR",
            description = "A search-and-rescue pilot crosses a desert storm to recover a downed orbital capsule.",
            streamUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerEscapes.mp4",
            posterRes = 0,
            heroRes = R.drawable.img_hero_solaris,
        ),
        VodItem(
            id = "mov_glass_harbor",
            title = "Glass Harbor",
            isSeries = false,
            genres = listOf("Drama"),
            runtime = "1h 52m",
            year = 2024,
            rating = 7.8,
            audioSpec = "Dolby 5.1",
            qualityBadge = "1080p",
            description = "A dockyard archivist traces a vanished cargo liner through forty years of maritime logs.",
            streamUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerFun.mp4",
            posterRes = 0,
            heroRes = R.drawable.img_card_abyssal_deep,
        ),
        VodItem(
            id = "mov_velvet_run",
            title = "Velvet Run",
            isSeries = false,
            genres = listOf("Action"),
            runtime = "1h 49m",
            year = 2025,
            rating = 7.7,
            audioSpec = "Dolby 5.1",
            qualityBadge = "4K HDR",
            description = "Two courier siblings race across alpine tunnels before border checkpoints lock down at dawn.",
            streamUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerBlazes.mp4",
            posterRes = 0,
            heroRes = R.drawable.img_card_neon_drift,
        ),
        VodItem(
            id = "mov_north_spire",
            title = "North Spire",
            isSeries = false,
            genres = listOf("Drama", "Sci-Fi"),
            runtime = "2h 11m",
            year = 2026,
            rating = 8.5,
            audioSpec = "Dolby Atmos",
            qualityBadge = "4K HDR",
            description = "Climbers ascending an isolated weather tower encounter an aurora anomaly rewriting radio time.",
            streamUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/TearsOfSteel.mp4",
            posterRes = 0,
            heroRes = R.drawable.img_card_highland_echo,
        ),
        VodItem(
            id = "mov_deep_current",
            title = "Deep Current",
            isSeries = false,
            genres = listOf("Sci-Fi", "Drama"),
            runtime = "1h 56m",
            year = 2025,
            rating = 8.1,
            audioSpec = "Dolby Atmos",
            qualityBadge = "4K HDR",
            description = "An autonomous submersible maps volcanic vents beneath the Mariana shelf.",
            streamUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ElephantsDream.mp4",
            posterRes = 0,
            heroRes = R.drawable.img_card_abyssal_deep,
        ),
        VodItem(
            id = "mov_solstice_gate",
            title = "Solstice Gate",
            isSeries = false,
            genres = listOf("Sci-Fi", "Action"),
            runtime = "2h 19m",
            year = 2026,
            rating = 8.3,
            audioSpec = "Dolby Atmos",
            qualityBadge = "4K HDR",
            description = "Mission control races a solar flare window to bring home the first lunar observatory crew.",
            streamUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/Sintel.mp4",
            posterRes = 0,
            heroRes = R.drawable.img_hero_solaris,
        ),
    )

    val series: List<VodItem> = listOf(
        VodItem(
            id = "ser_highland_echo",
            title = "Highland Echo",
            isSeries = true,
            genres = listOf("Drama", "Mystery"),
            runtime = "3 Seasons • 24 Eps",
            year = 2026,
            rating = 8.8,
            audioSpec = "Dolby Atmos",
            qualityBadge = "4K HDR",
            description = "Secrets of a remote fjord town unravel whenever the northern beacon cuts through the blue-hour fog.",
            streamUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerEscapes.mp4",
            posterRes = 0,
            heroRes = R.drawable.img_card_highland_echo,
            isTrending = true,
            seasons = 3,
            episodeCount = 24,
        ),
        VodItem(
            id = "ser_orbital",
            title = "Orbital Watch",
            isSeries = true,
            genres = listOf("Sci-Fi", "Action"),
            runtime = "2 Seasons • 16 Eps",
            year = 2026,
            rating = 8.5,
            audioSpec = "Dolby Atmos",
            qualityBadge = "4K HDR",
            description = "Deep-space engineers race to stabilize a ring-planet relay station before solar winter locks them out.",
            streamUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/TearsOfSteel.mp4",
            posterRes = 0,
            heroRes = R.drawable.img_hero_solaris,
            isTrending = true,
            seasons = 2,
            episodeCount = 16,
        ),
        VodItem(
            id = "ser_tokyo_night",
            title = "Midnight Express",
            isSeries = true,
            genres = listOf("Action", "Drama"),
            runtime = "1 Season • 10 Eps",
            year = 2025,
            rating = 7.9,
            audioSpec = "Dolby 5.1",
            qualityBadge = "4K HDR",
            description = "Interlocking stories of couriers, detectives, and night-shift musicians crossing paths under neon rain.",
            streamUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerFun.mp4",
            posterRes = 0,
            heroRes = R.drawable.img_card_neon_drift,
            seasons = 1,
            episodeCount = 10,
        ),
        VodItem(
            id = "ser_blue_planet",
            title = "Blue Meridian",
            isSeries = true,
            genres = listOf("Documentary", "Drama"),
            runtime = "2 Seasons • 12 Eps",
            year = 2026,
            rating = 9.1,
            audioSpec = "Dolby Atmos",
            qualityBadge = "4K HDR",
            description = "An intimate look at pelagic highways and the species navigating Earth's deepest ocean corridors.",
            streamUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ElephantsDream.mp4",
            posterRes = 0,
            heroRes = R.drawable.img_card_abyssal_deep,
            seasons = 2,
            episodeCount = 12,
        ),
        VodItem(
            id = "ser_solaris_watch",
            title = "Solaris Dawn",
            isSeries = true,
            genres = listOf("Sci-Fi", "Drama"),
            runtime = "2 Seasons • 18 Eps",
            year = 2025,
            rating = 8.3,
            audioSpec = "Dolby Atmos",
            qualityBadge = "4K HDR",
            description = "Orbital navigators chart an uncharted binary star system on the outer rim.",
            streamUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerBlazes.mp4",
            posterRes = 0,
            heroRes = R.drawable.img_hero_solaris,
            seasons = 2,
            episodeCount = 18,
        ),
        VodItem(
            id = "ser_nordic_abyss",
            title = "Nordic Abyss",
            isSeries = true,
            genres = listOf("Drama", "Mystery"),
            runtime = "1 Season • 8 Eps",
            year = 2026,
            rating = 8.6,
            audioSpec = "Dolby 5.1",
            qualityBadge = "4K HDR",
            description = "A marine salvage crew uncovers a cold-war capsule deep in the Norwegian trench.",
            streamUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4",
            posterRes = 0,
            heroRes = R.drawable.img_card_abyssal_deep,
            seasons = 1,
            episodeCount = 8,
        ),
        VodItem(
            id = "ser_neon_precinct",
            title = "Neon Precinct",
            isSeries = true,
            genres = listOf("Action", "Drama"),
            runtime = "2 Seasons • 20 Eps",
            year = 2025,
            rating = 8.1,
            audioSpec = "Dolby 5.1",
            qualityBadge = "4K HDR",
            description = "Night-shift cyber analysts track signal hijackers across a sleepless bayfront metropolis.",
            streamUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerBlazes.mp4",
            posterRes = 0,
            heroRes = R.drawable.img_card_neon_drift,
            seasons = 2,
            episodeCount = 20,
        ),
        VodItem(
            id = "ser_crown_harbor",
            title = "Crown Harbor",
            isSeries = true,
            genres = listOf("Drama"),
            runtime = "3 Seasons • 30 Eps",
            year = 2024,
            rating = 8.4,
            audioSpec = "Dolby 5.1",
            qualityBadge = "1080p",
            description = "Generations of shipbuilders fight to keep an independent coastal yard afloat.",
            streamUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/Sintel.mp4",
            posterRes = 0,
            heroRes = R.drawable.img_card_highland_echo,
            seasons = 3,
            episodeCount = 30,
        ),
        VodItem(
            id = "ser_starlight_bay",
            title = "Starlight Bay",
            isSeries = true,
            genres = listOf("Drama", "Mystery"),
            runtime = "1 Season • 10 Eps",
            year = 2026,
            rating = 8.0,
            audioSpec = "Dolby 5.1",
            qualityBadge = "4K HDR",
            description = "When coastal tides reveal an old radio bunker, a small island town reopens a cold case.",
            streamUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerEscapes.mp4",
            posterRes = 0,
            heroRes = R.drawable.img_card_abyssal_deep,
            seasons = 1,
            episodeCount = 10,
        ),
        VodItem(
            id = "ser_vector_zero",
            title = "Vector Zero",
            isSeries = true,
            genres = listOf("Sci-Fi", "Action"),
            runtime = "2 Seasons • 16 Eps",
            year = 2025,
            rating = 8.2,
            audioSpec = "Dolby Atmos",
            qualityBadge = "4K HDR",
            description = "Test pilots push experimental atmospheric craft through upper-stratosphere corridors.",
            streamUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/TearsOfSteel.mp4",
            posterRes = 0,
            heroRes = R.drawable.img_hero_solaris,
            seasons = 2,
            episodeCount = 16,
        ),
        VodItem(
            id = "ser_drift_circuit",
            title = "Drift Circuit",
            isSeries = true,
            genres = listOf("Action"),
            runtime = "1 Season • 8 Eps",
            year = 2026,
            rating = 7.8,
            audioSpec = "Dolby 5.1",
            qualityBadge = "4K HDR",
            description = "Privateer street teams rebuild classic coupes for mountain time-attack championships.",
            streamUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerFun.mp4",
            posterRes = 0,
            heroRes = R.drawable.img_card_neon_drift,
            seasons = 1,
            episodeCount = 8,
        ),
        VodItem(
            id = "ser_winter_beacon",
            title = "Winter Beacon",
            isSeries = true,
            genres = listOf("Drama", "Mystery"),
            runtime = "2 Seasons • 14 Eps",
            year = 2026,
            rating = 8.7,
            audioSpec = "Dolby Atmos",
            qualityBadge = "4K HDR",
            description = "An arctic weather station crew discovers encrypted broadcasts hidden inside static storms.",
            streamUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ElephantsDream.mp4",
            posterRes = 0,
            heroRes = R.drawable.img_card_highland_echo,
            seasons = 2,
            episodeCount = 14,
        ),
    )
}
