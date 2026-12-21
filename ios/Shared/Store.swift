import Foundation

enum Store {
    private static let defaults: UserDefaults = {
        let bundle = Bundle.main.bundleIdentifier!
        let id = bundle.hasSuffix(".widget") ? String(bundle.dropLast(7)) : bundle
        return UserDefaults(suiteName: "group." + id)!
    }()
    static func read() -> Feed {
        guard let data = defaults.data(forKey: "feed"),
              let feed = try? JSONDecoder().decode(Feed.self, from: data) else { return Feed() }
        return feed
    }
    static func save(_ feed: Feed) {
        if let data = try? JSONEncoder().encode(feed) { defaults.set(data, forKey: "feed") }
    }
    private static func fetch(_ author: Author) async -> [Post] {
        guard Author.valid(author.handle) else { return [] }
        for host in ["nitter.netbub.com", "nitter.mizuki.st"] {
            guard !Task.isCancelled else { break }
            let url = URL(string: "https://\(host)/\(author.handle)/rss")!
            var request = URLRequest(url: url, cachePolicy: .reloadIgnoringLocalCacheData, timeoutInterval: 6)
            request.setValue("OrbitFeed/1.1 (iOS RSS reader)", forHTTPHeaderField: "User-Agent")
            do {
                let (data, response) = try await URLSession.shared.data(for: request)
                guard response.url?.host == host, (response as? HTTPURLResponse)?.statusCode == 200 else { continue }
                let posts = RSS(author.handle).parse(data)
                if !posts.isEmpty { return posts }
            } catch { continue }
        }
        return []
    }
    static func refresh() async -> Feed {
        let requested = read().authors
        guard !requested.isEmpty else { return read() }
        let posts = await withTaskGroup(of: [Post].self) { group in
            for author in requested.prefix(6) { group.addTask { await fetch(author) } }
            var all = [Post]()
            for await batch in group { all += batch }
            return all
        }
        var current = read()
        guard current.authors == requested, !Task.isCancelled else { return current }
        current.failed = requested.filter { a in !posts.contains { $0.handle.lowercased() == a.id } }.map(\.handle)
        if !posts.isEmpty { current.updated = Date() }
        current.merge(posts)
        save(current)
        return current
    }
}
