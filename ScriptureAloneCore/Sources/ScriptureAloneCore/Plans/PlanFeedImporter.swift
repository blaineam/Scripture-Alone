import Foundation

/// A source of web requests. The app hands in `URLSession`; tests hand in a fixed table.
public protocol PlanFetching: Sendable {
    func fetch(_ url: URL) async throws -> (Data, HTTPURLResponse)
}

extension URLSession: PlanFetching {
    public func fetch(_ url: URL) async throws -> (Data, HTTPURLResponse) {
        var request = URLRequest(url: url)
        request.timeoutInterval = 20
        request.setValue("application/json, application/rss+xml, application/xml;q=0.9", forHTTPHeaderField: "Accept")
        let (body, response) = try await bytes(for: request)
        guard let http = response as? HTTPURLResponse else { throw PlanFeedError.badResponse(0) }
        do {
            return (try await body.collected(upTo: PlanFeedImporter.maxResponseBytes), http)
        } catch {
            body.task.cancel()
            throw error
        }
    }
}

extension AsyncSequence where Element == UInt8 {
    /// The whole body, or `notAFeed` as soon as it runs past `limit` bytes.
    func collected(upTo limit: Int) async throws -> Data {
        var body: [UInt8] = []
        for try await byte in self {
            guard body.count < limit else { throw PlanFeedError.notAFeed }
            body.append(byte)
        }
        return Data(body)
    }
}

public enum PlanFeedError: Error, Equatable, Sendable {
    /// The request never reached the server: no network, a timeout, a dead host.
    case offline
    case badResponse(Int)
    /// Reached a server that answered with neither a WordPress API nor a feed.
    case notAFeed
    /// A feed with no title that names a passage.
    case noReadings
    case badURL
}

/// One post of a feed, reduced to what a plan needs.
public struct FeedEntry: Equatable, Sendable {
    public let title: String
    /// "yyyy-MM-dd"
    public let date: String
    public let link: URL?
    public init(title: String, date: String, link: URL?) {
        self.title = title
        self.date = date
        self.link = link
    }
}

public struct FeedCategory: Equatable, Sendable, Identifiable {
    public let id: Int
    public let name: String
    public let count: Int
}

/// A post's commentary, fetched on demand and shown with a link back. Never bundled; the app may keep
/// the last one it fetched on the device, for reading offline (`StudyCache`).
public struct StudyPost: Codable, Equatable, Sendable {
    public let title: String
    public let date: String
    public let link: URL?
    public let text: String

    public init(title: String, date: String, link: URL?, text: String) {
        self.title = title
        self.date = date
        self.link = link
        self.text = text
    }
}

/// Reads a reading-plan schedule from a WordPress site or an RSS feed: the *schedule* only. Each
/// post's title names the passage for its date; the passage text is read from the reader's own
/// translation, so nothing a site republishes is copied.
public struct PlanFeedImporter: Sendable {
    /// At most 16 MB of an answer, as on Android: a page, feed or yearly plan is far smaller.
    static let maxResponseBytes = 16 * 1024 * 1024

    public let fetcher: any PlanFetching

    public init(fetcher: any PlanFetching) {
        self.fetcher = fetcher
    }

    /// Disciples Church's Bible reading plan, the first source: category 2 is the daily reading,
    /// category 7 the Saturday Study.
    public static let disciplesChurch = Preset(
        name: "Disciples Church Bible Reading Plan",
        site: URL(string: "https://discipleschurch.com/bible")!,
        scheduleCategory: 2, studyCategory: 7,
        planPage: URL(string: "https://discipleschurch.com/bible/download/"))

    public struct Preset: Sendable {
        public let name: String
        public let site: URL
        public let scheduleCategory: Int
        public let studyCategory: Int?
        /// A page that links the site's yearly plan as a PDF — the whole year's schedule, ahead of the posts.
        public let planPage: URL?
    }

    /// The built-in source whose site this is, so a plan made earlier finds its plan page again.
    public static func preset(for site: URL) -> Preset? {
        site == disciplesChurch.site ? disciplesChurch : nil
    }

    // MARK: Pasted addresses

    /// Where a pasted address leads: a site root to try the WordPress API on, or a feed.
    public enum Endpoint: Equatable, Sendable {
        case wordPress(site: URL, category: Int?)
        case rss(URL)
    }

    /// Reads whatever the reader pasted. An address inside `/wp-json/` or with a `?cat=`/`categories=`
    /// names its category; one ending in `/feed` is RSS; anything else is a site to try both on.
    public static func endpoints(for pasted: String) -> [Endpoint] {
        var text = pasted.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !text.isEmpty else { return [] }
        if !text.contains("://") { text = "https://" + text }
        guard let url = URL(string: text), let host = url.host, host.contains("."),
              url.scheme == "https" || url.scheme == "http" else { return [] }
        let items = URLComponents(url: url, resolvingAgainstBaseURL: false)?.queryItems ?? []
        let category = items.first { ["categories", "cat", "categories[0]"].contains($0.name) }
            .flatMap { $0.value.flatMap { Int($0.split(separator: ",")[0]) } }
        var base = url.absoluteString
        if let range = base.range(of: "/wp-json") { base = String(base[..<range.lowerBound]) }
        base = base.components(separatedBy: "?")[0]
        while base.hasSuffix("/") { base.removeLast() }
        let path = url.path.lowercased()
        if path.contains("/wp-json") {
            return URL(string: base).map { [.wordPress(site: $0, category: category)] } ?? []
        }
        if path.hasSuffix("/feed") || path.hasSuffix("/feed/") || path.hasSuffix(".xml") || path.hasSuffix("/rss") {
            return [.rss(url)]
        }
        guard let site = URL(string: base) else { return [] }
        let feed = URL(string: base + "/feed/")
        return [.wordPress(site: site, category: category)] + (feed.map { [.rss($0)] } ?? [])
    }

    // MARK: Fetching

    private func restURL(_ site: URL, _ route: String, _ query: [String: String]) -> URL? {
        var components = URLComponents(url: site.appendingPathComponent("wp-json/wp/v2/\(route)"), resolvingAgainstBaseURL: false)
        components?.queryItems = query.sorted { $0.key < $1.key }.map { URLQueryItem(name: $0.key, value: $0.value) }
        return components?.url
    }

    private func get(_ url: URL) async throws -> (Data, HTTPURLResponse) {
        do {
            let (data, response) = try await fetcher.fetch(url)
            guard (200..<300).contains(response.statusCode) else { throw PlanFeedError.badResponse(response.statusCode) }
            return (data, response)
        } catch let error as PlanFeedError {
            throw error
        } catch is CancellationError {
            throw CancellationError()
        } catch {
            throw PlanFeedError.offline
        }
    }

    /// The site's categories that hold posts, most posts first — for choosing which one is the plan.
    public func categories(site: URL) async throws -> [FeedCategory] {
        guard let url = restURL(site, "categories", ["per_page": "100", "hide_empty": "true", "_fields": "id,name,count"]) else {
            throw PlanFeedError.badURL
        }
        let (data, _) = try await get(url)
        guard let rows = try? JSONSerialization.jsonObject(with: data) as? [[String: Any]] else { throw PlanFeedError.notAFeed }
        return rows.compactMap { row in
            guard let id = row["id"] as? Int, let name = row["name"] as? String else { return nil }
            return FeedCategory(id: id, name: Self.plainText(name), count: row["count"] as? Int ?? 0)
        }
        .sorted { $0.count > $1.count }
    }

    /// Posts oldest first, from `after` on, at most `limit`. A WordPress site is paged 100 at a time.
    public func entries(_ endpoint: Endpoint, after: Date? = nil, limit: Int = 400) async throws -> [FeedEntry] {
        switch endpoint {
        case .rss(let url):
            let (data, _) = try await get(url)
            return try Self.parseRSS(data).sorted { $0.date < $1.date }
        case .wordPress(let site, let category):
            var result: [FeedEntry] = []
            var page = 1
            var pages = 1
            while page <= pages, result.count < limit {
                var query = ["per_page": "100", "page": String(page), "orderby": "date", "order": "asc",
                             "_fields": "id,date,title,link"]
                if let category { query["categories"] = String(category) }
                if let after { query["after"] = Self.isoDateTime(after) }
                guard let url = restURL(site, "posts", query) else { throw PlanFeedError.badURL }
                let data: Data
                let response: HTTPURLResponse
                do {
                    (data, response) = try await get(url)
                } catch PlanFeedError.badResponse(400) where page > 1 {
                    break // WordPress answers 400 for a page past the last.
                }
                pages = Int(response.value(forHTTPHeaderField: "X-WP-TotalPages") ?? "") ?? pages
                guard let rows = try? JSONSerialization.jsonObject(with: data) as? [[String: Any]] else { throw PlanFeedError.notAFeed }
                for row in rows {
                    guard let date = row["date"] as? String, date.count >= 10,
                          let title = (row["title"] as? [String: Any])?["rendered"] as? String else { continue }
                    result.append(FeedEntry(title: Self.plainText(title), date: String(date.prefix(10)),
                                            link: (row["link"] as? String).flatMap(URL.init(string:))))
                }
                page += 1
            }
            return Array(result.prefix(limit))
        }
    }

    /// Tries each endpoint a pasted address could mean, in order, until one answers with posts.
    public func entries(forPasted pasted: String, after: Date? = nil, limit: Int = 400) async throws -> (Endpoint, [FeedEntry]) {
        let candidates = Self.endpoints(for: pasted)
        guard !candidates.isEmpty else { throw PlanFeedError.badURL }
        var failure: Error = PlanFeedError.notAFeed
        for endpoint in candidates {
            do {
                let found = try await entries(endpoint, after: after, limit: limit)
                if !found.isEmpty { return (endpoint, found) }
            } catch {
                // Offline outranks "not a feed": the next candidate would fail the same way.
                if case PlanFeedError.offline = error { throw error }
                failure = error
            }
        }
        throw failure
    }

    // MARK: Making a plan

    public struct Import: Sendable {
        public let plan: ReadingPlan
        /// Titles that named no passage (an "About" page, a banner post), for the reader to see.
        public let skipped: [String]
    }

    /// Turns posts into a plan: one day per date, each holding the passages its titles name.
    ///
    /// - Parameters:
    ///   - keepingFrom: drop days dated before this ("yyyy-MM-dd") once the projection has used them. A
    ///     followed site is read from years back so its last pass through the same reading order can
    ///     be found, but the plan only keeps the recent days.
    ///   - projecting: add the days the site has not posted yet (`projection`).
    ///   - scheduled: days the site has published ahead of its posts (`parseScheduleText`); the ones after the
    ///     last post are used as they are, and `projecting` is only the fallback when there are none.
    public static func plan(from entries: [FeedEntry], title: String, source: PlanSource,
                            keepingFrom: String? = nil, projecting: Bool = false, scheduled: [PlanDay] = []) throws -> Import {
        var byDate: [String: (label: String?, passages: [PlanPassage])] = [:]
        var skipped: [String] = []
        for entry in entries.sorted(by: { $0.date < $1.date }) {
            guard let parsed = parseTitle(entry.title) else {
                skipped.append(entry.title)
                continue
            }
            var day = byDate[entry.date] ?? (parsed.label, [])
            for passage in parsed.passages where !day.passages.contains(passage) { day.passages.append(passage) }
            byDate[entry.date] = day
        }
        guard !byDate.isEmpty else { throw PlanFeedError.noReadings }
        var days = byDate.keys.sorted().enumerated().map { offset, date in
            PlanDay(index: offset, date: date, label: byDate[date]?.label, passages: byDate[date]?.passages ?? [])
        }
        let lastPosted = days.last?.date ?? ""
        let published = scheduled.filter { ($0.date ?? "") > lastPosted }.map {
            PlanDay(index: 0, date: $0.date, label: $0.label, passages: $0.passages, projected: true)
        }
        let ahead = !published.isEmpty ? published : projecting ? projection(after: days, pool: days, sharesHistory: true) : []
        if let keepingFrom {
            days = days.filter { ($0.date ?? "") >= keepingFrom }
            guard !days.isEmpty else { throw PlanFeedError.noReadings }
        }
        // Weekdays with no reading anywhere are the source's rest days (needs a few weeks to tell).
        var skip: Set<Int> = []
        if days.count >= 14 { skip = Set(1...7).subtracting(weekdays(of: days)) }
        days = (days + ahead).enumerated().map { offset, day in
            PlanDay(index: offset, date: day.date, label: day.label, passages: day.passages, projected: day.projected)
        }
        let id = "import-" + String(stableHash(source.siteURL.absoluteString + title), radix: 36)
        let plan = ReadingPlan(id: id, kind: .imported, title: title,
                               summary: "Schedule from \(source.name). The text is read in your translation.",
                               days: days, skipWeekdays: skip, source: source)
        return Import(plan: plan, skipped: skipped)
    }

    // MARK: Days not posted yet

    private static var utc: Calendar {
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = TimeZone(identifier: "UTC") ?? .current
        return calendar
    }

    private static func parts(_ iso: String) -> [Int] { iso.split(separator: "-").compactMap { Int($0) } }

    /// Calendar weekdays (1 = Sunday … 7 = Saturday) that carry a reading.
    private static func weekdays(of days: [PlanDay]) -> Set<Int> {
        let calendar = utc
        var seen: Set<Int> = []
        for case let date? in days.map(\.date) {
            let p = parts(date)
            if p.count == 3, let d = calendar.date(from: DateComponents(year: p[0], month: p[1], day: p[2])) {
                seen.insert(calendar.component(.weekday, from: d))
            }
        }
        return seen
    }

    /// The days after `days` a site has not posted yet, guessed from the last time it ran the same reading
    /// order. A church that reads a book a chapter a day posts each day's reading on the day, so the
    /// feed has nothing ahead of today — but it runs the same order every few years, so where the last
    /// reading sat in an earlier pass, what followed it then is what comes next. The days that follow
    /// are laid on the weekdays that earlier pass read on, and stop where it changed year (the order
    /// past that point is not known to repeat). Empty when none of the last few days is found in an
    /// earlier pass — the real posts take over as they appear, so a wrong guess is short-lived.
    ///
    /// - Parameters:
    ///   - pool: the days to look for the earlier pass in.
    ///   - sharesHistory: `pool` is `days` itself, so only the days before the one being matched count.
    public static func projection(after days: [PlanDay], pool: [PlanDay], sharesHistory: Bool = false) -> [PlanDay] {
        guard let lastDate = days.last?.date else { return [] }
        // The last day may have no twin (a weekly study the earlier pass didn't post), so try a week back.
        for k in days.indices.reversed().prefix(8) {
            let anchor = days[k]
            guard !anchor.passages.isEmpty else { continue }
            let previous = k >= 1 ? days[k - 1].passages : nil
            let end = sharesHistory ? k : pool.count
            guard let match = (0..<end).reversed().first(where: { j in
                pool[j].passages == anchor.passages && (previous == nil || j == 0 || pool[j - 1].passages == previous)
            }), let matchDate = pool[match].date else { continue }
            let year = parts(matchDate).first
            let tail = Array(pool[(match + 1)...].prefix { $0.date.flatMap(parts)?.first == year && !$0.passages.isEmpty }.prefix(400))
            // The days it read on then — a pass found in the plan itself reads on today's days, a Saturday
            // study among them, which the days to come don't repeat.
            let posting = weekdays(of: tail.count >= 5 ? tail : Array(pool[max(0, match - 14)...match]) + tail)
            return lay(tail, after: lastDate, on: posting, from: days.count)
        }
        return []
    }

    // MARK: Published yearly plan (PDF)

    /// The newest yearly plan PDF linked from `page`, with the year in its file name. Nil when the page links none.
    public func latestPlanPDF(page: URL) async throws -> (data: Data, year: Int?)? {
        let (html, _) = try await get(page)
        let text = String(decoding: html, as: UTF8.self)
        guard let links = try? NSRegularExpression(pattern: #"href\s*=\s*["']([^"']+\.pdf)["']"#, options: .caseInsensitive) else { return nil }
        let ns = text as NSString
        var best: (url: URL, year: Int?)?
        for match in links.matches(in: text, range: NSRange(location: 0, length: ns.length)) {
            guard let url = URL(string: ns.substring(with: match.range(at: 1)), relativeTo: page)?.absoluteURL else { continue }
            let year = url.lastPathComponent.range(of: #"20\d\d"#, options: .regularExpression).flatMap { Int(url.lastPathComponent[$0]) }
            if best == nil || (year ?? 0) > (best?.year ?? 0) { best = (url, year) }
        }
        guard let best else { return nil }
        let (data, _) = try await get(best.url)
        return (data, best.year)
    }

    /// A yearly plan's text — rows of "Title, Week of 5-Jan, five readings Monday to Friday" — as dated days.
    /// The text may come out of a PDF laid out or run together; only the order of the words is used. The
    /// year is the one in the file name (or the "-- 2026 --" in the page header); a first week that starts in
    /// December belongs to the year before, and the year turns over when the months wrap. Rows that don't
    /// hold five readings are left out.
    public static func parseScheduleText(_ raw: String, year: Int?) -> [PlanDay] {
        let flat = raw.split(whereSeparator: \.isWhitespace).joined(separator: " ")
        let ns = flat as NSString
        let full = NSRange(location: 0, length: ns.length)
        var year = year
        if year == nil, let header = try? NSRegularExpression(pattern: #"--\s*(20\d\d)\s*--"#).firstMatch(in: flat, range: full) {
            year = Int(ns.substring(with: header.range(at: 1)))
        }
        guard var current = year else { return [] }
        let months = ["Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"]
        let reading = #"(?:[1-3] )?[A-Z][a-z]+(?: of [A-Z][a-z]+)? \d+"#
        guard let one = try? NSRegularExpression(pattern: reading), let row = try? NSRegularExpression(
            pattern: "(\\d{1,2})-(\(months.joined(separator: "|")))((?: \(reading)){5})") else { return [] }
        let calendar = utc
        var result: [PlanDay] = []
        var previousMonth = 0
        var cursor = 0
        for match in row.matches(in: flat, range: full) {
            let before = ns.substring(with: NSRange(location: cursor, length: match.range.location - cursor))
            cursor = match.range.location + match.range.length
            let label = before.split(separator: " ").filter { $0.contains { $0.isLowercase } }.joined(separator: " ")
            guard let day = Int(ns.substring(with: match.range(at: 1))),
                  let month = months.firstIndex(of: ns.substring(with: match.range(at: 2))).map({ $0 + 1 }) else { continue }
            if result.isEmpty, month == 12 { current -= 1 } else if month < previousMonth { current += 1 }
            previousMonth = month
            guard let monday = calendar.date(from: DateComponents(year: current, month: month, day: day)) else { continue }
            let cells = ns.substring(with: match.range(at: 3)) as NSString
            let refs = one.matches(in: cells as String, range: NSRange(location: 0, length: cells.length)).map { cells.substring(with: $0.range) }
            guard refs.count == 5 else { continue }
            for (offset, text) in refs.enumerated() {
                guard let passage = ReferenceParser.parseAnyLanguage(text.trimmingCharacters(in: .whitespaces)),
                      let date = calendar.date(byAdding: .day, value: offset, to: monday) else { continue }
                let c = calendar.dateComponents([.year, .month, .day], from: date)
                result.append(PlanDay(index: result.count,
                                      date: String(format: "%04d-%02d-%02d", c.year ?? 0, c.month ?? 0, c.day ?? 0),
                                      label: label.isEmpty ? nil : label, passages: [PlanPassage(passage)]))
            }
        }
        return result
    }

    /// `source`'s readings on the weekdays in `posting`, one day each, from the day after `date`.
    private static func lay(_ source: [PlanDay], after date: String, on posting: Set<Int>, from index: Int) -> [PlanDay] {
        let calendar = utc
        let p = parts(date)
        guard !posting.isEmpty, p.count == 3, var cursor = calendar.date(from: DateComponents(year: p[0], month: p[1], day: p[2])) else { return [] }
        var result: [PlanDay] = []
        for day in source {
            repeat {
                guard let next = calendar.date(byAdding: .day, value: 1, to: cursor) else { return result }
                cursor = next
            } while !posting.contains(calendar.component(.weekday, from: cursor))
            let c = calendar.dateComponents([.year, .month, .day], from: cursor)
            result.append(PlanDay(index: index + result.count, date: String(format: "%04d-%02d-%02d", c.year ?? 0, c.month ?? 0, c.day ?? 0),
                                  label: day.label, passages: day.passages, projected: true))
        }
        return result
    }

    /// "Epistle- 1 Corinthians 5" → label "Epistle", passage 1 Corinthians 5. A title that is itself a
    /// reference ("Psalms 23-24", "Genesis 1:1 - 2:3") has no label. Nil when no reference is found.
    public static func parseTitle(_ title: String) -> (label: String?, passages: [PlanPassage])? {
        let text = plainText(title)
        if let whole = ReferenceParser.parseAnyLanguage(text) { return (nil, [PlanPassage(whole)]) }
        // Try the text after each "label separator" in turn: "Epistle- 1 Corinthians 5", "Day 4: John 3".
        let separators = try? NSRegularExpression(pattern: #"\s*[-–—:|]\s+"#)
        let ns = text as NSString
        let matches = separators?.matches(in: text, range: NSRange(location: 0, length: ns.length)) ?? []
        for match in matches {
            let label = ns.substring(to: match.range.location).trimmingCharacters(in: .whitespaces)
            let tail = ns.substring(from: match.range.location + match.range.length)
            if let one = ReferenceParser.parseAnyLanguage(tail) {
                return (label.isEmpty ? nil : label, [PlanPassage(one)])
            }
            let list = ReferenceParser.parseList(tail, language: "en").filter { $0.book.chapterCount >= $0.startChapter }
            if !list.isEmpty, list.count == 1 || ReferenceParser.parseAnyLanguage(String(tail.split(separator: ";").first ?? "")) != nil {
                return (label.isEmpty ? nil : label, list.map(PlanPassage.init))
            }
        }
        return nil
    }

    // MARK: Weekly study

    /// The most recent commentary post published on or before `date`, with its text as plain
    /// paragraphs. Fetched each time it is wanted; the caller shows it with `link` as the credit.
    public func latestStudy(source: PlanSource, onOrBefore date: String) async throws -> StudyPost? {
        guard let root = source.apiRoot, let category = source.studyCategory else { return nil }
        let site = root.deletingLastPathComponent().deletingLastPathComponent().deletingLastPathComponent()
        guard let url = restURL(site, "posts", ["categories": String(category), "per_page": "1", "orderby": "date",
                                                "order": "desc", "before": date + "T23:59:59",
                                                "_fields": "id,date,title,link,content"]) else { throw PlanFeedError.badURL }
        let (data, _) = try await get(url)
        guard let rows = try? JSONSerialization.jsonObject(with: data) as? [[String: Any]] else { throw PlanFeedError.notAFeed }
        guard let row = rows.first, let title = (row["title"] as? [String: Any])?["rendered"] as? String,
              let html = (row["content"] as? [String: Any])?["rendered"] as? String else { return nil }
        return StudyPost(title: Self.plainText(title), date: String((row["date"] as? String ?? "").prefix(10)),
                         link: (row["link"] as? String).flatMap(URL.init(string:)), text: Self.paragraphs(fromHTML: html))
    }

    /// The REST root of a WordPress site.
    public static func apiRoot(of site: URL) -> URL { site.appendingPathComponent("wp-json/wp/v2") }

    // MARK: Text

    static func isoDateTime(_ date: Date) -> String {
        let f = DateFormatter()
        f.locale = Locale(identifier: "en_US_POSIX")
        f.dateFormat = "yyyy-MM-dd'T'HH:mm:ss"
        return f.string(from: date)
    }

    /// Tags dropped, entities decoded, whitespace collapsed.
    static func plainText(_ html: String) -> String {
        decodeEntities(html.replacingOccurrences(of: "<[^>]+>", with: "", options: .regularExpression))
            .replacingOccurrences(of: #"\s+"#, with: " ", options: .regularExpression)
            .trimmingCharacters(in: .whitespacesAndNewlines)
    }

    /// Post HTML as plain text, one blank line between paragraphs.
    static func paragraphs(fromHTML html: String) -> String {
        var s = html
        s = s.replacingOccurrences(of: #"(?is)<(script|style)[^>]*>.*?</\1>"#, with: "", options: .regularExpression)
        s = s.replacingOccurrences(of: #"(?i)</(p|div|h[1-6]|li|blockquote)>|<br\s*/?>"#, with: "\n\n", options: .regularExpression)
        s = s.replacingOccurrences(of: "<[^>]+>", with: "", options: .regularExpression)
        s = decodeEntities(s)
        let blocks = s.components(separatedBy: "\n").map {
            $0.replacingOccurrences(of: #"[ \t]+"#, with: " ", options: .regularExpression).trimmingCharacters(in: .whitespaces)
        }
        return blocks.filter { !$0.isEmpty }.joined(separator: "\n\n")
    }

    static func decodeEntities(_ s: String) -> String {
        guard s.contains("&") else { return s }
        let named = ["amp": "&", "lt": "<", "gt": ">", "quot": "\"", "apos": "'", "nbsp": " ", "ndash": "–", "mdash": "—",
                     "lsquo": "‘", "rsquo": "’", "ldquo": "“", "rdquo": "”", "hellip": "…"]
        var out = ""
        var rest = Substring(s)
        while let amp = rest.firstIndex(of: "&") {
            out += rest[..<amp]
            let after = rest[rest.index(after: amp)...]
            if let semi = after.prefix(10).firstIndex(of: ";") {
                let name = String(after[..<semi])
                var decoded: String?
                if name.hasPrefix("#x") || name.hasPrefix("#X") {
                    decoded = UInt32(name.dropFirst(2), radix: 16).flatMap(Unicode.Scalar.init).map(String.init)
                } else if name.hasPrefix("#") {
                    decoded = UInt32(name.dropFirst()).flatMap(Unicode.Scalar.init).map(String.init)
                } else {
                    decoded = named[name]
                }
                if let decoded {
                    out += decoded
                    rest = after[after.index(after: semi)...]
                    continue
                }
            }
            out.append("&")
            rest = after
        }
        return out + rest
    }

    // MARK: RSS

    static func parseRSS(_ data: Data) throws -> [FeedEntry] {
        let delegate = RSSDelegate()
        let parser = XMLParser(data: data)
        parser.delegate = delegate
        guard parser.parse(), !delegate.entries.isEmpty else { throw PlanFeedError.notAFeed }
        return delegate.entries
    }
}

extension PlanFeedImporter {
    /// A hash that is the same on every launch (`Hasher` is seeded per process): FNV-1a.
    static func stableHash(_ string: String) -> UInt64 {
        var h: UInt64 = 0xcbf29ce484222325
        for byte in string.utf8 { h = (h ^ UInt64(byte)) &* 0x100000001b3 }
        return h
    }
}

private final class RSSDelegate: NSObject, XMLParserDelegate {
    var entries: [FeedEntry] = []
    private var inItem = false
    private var element = ""
    private var title = ""
    private var link = ""
    private var pubDate = ""

    func parser(_ parser: XMLParser, didStartElement name: String, namespaceURI: String?, qualifiedName: String?,
                attributes: [String: String] = [:]) {
        element = name
        if name == "item" {
            inItem = true
            title = ""
            link = ""
            pubDate = ""
        }
    }

    func parser(_ parser: XMLParser, foundCharacters string: String) {
        guard inItem else { return }
        switch element {
        case "title": title += string
        case "link": link += string
        case "pubDate": pubDate += string
        default: break
        }
    }

    func parser(_ parser: XMLParser, foundCDATA data: Data) {
        guard inItem, let string = String(data: data, encoding: .utf8) else { return }
        self.parser(parser, foundCharacters: string)
    }

    func parser(_ parser: XMLParser, didEndElement name: String, namespaceURI: String?, qualifiedName: String?) {
        element = ""
        guard name == "item" else { return }
        inItem = false
        let f = DateFormatter()
        f.locale = Locale(identifier: "en_US_POSIX")
        f.timeZone = TimeZone(identifier: "UTC")
        f.dateFormat = "EEE, dd MMM yyyy HH:mm:ss Z"
        guard let date = f.date(from: pubDate.trimmingCharacters(in: .whitespacesAndNewlines)) else { return }
        f.dateFormat = "yyyy-MM-dd"
        entries.append(FeedEntry(title: PlanFeedImporter.plainText(title), date: f.string(from: date),
                                 link: URL(string: link.trimmingCharacters(in: .whitespacesAndNewlines))))
    }
}
