import Foundation

struct Author: Codable, Hashable, Identifiable {
    let handle: String
    var words: String
    var id: String { handle.lowercased() }
    static func valid(_ text: String) -> Bool {
        text.range(of: #"^[a-zA-Z0-9_]{1,15}$"#, options: .regularExpression) != nil
    }
    func matches(_ text: String) -> Bool {
        words.split(whereSeparator: { ",;\n".contains($0) }).contains { raw in
            let term = raw.trimmingCharacters(in: .whitespacesAndNewlines)
            guard !term.isEmpty else { return false }
            let pattern = #"(?<![\p{L}\p{N}_])"# + NSRegularExpression.escapedPattern(for: term) + #"(?![\p{L}\p{N}_])"#
            return text.range(of: pattern, options: [.regularExpression, .caseInsensitive]) != nil
        }
    }
}

struct Post: Codable, Identifiable {
    let id: String
    let handle: String
    let name: String
    let text: String
    let date: Date
    let avatar: URL?
    let photo: URL?
    var link: URL { URL(string: "https://x.com/\(handle)/status/\(id)")! }
}

struct Feed: Codable {
    var authors: [Author] = []
    var posts: [Post] = []
    var updated: Date?
    var failed: [String] = []
    var menu = false
    var selected = ""
    var visible: [Post] {
        posts.filter { selected.isEmpty || $0.handle.lowercased() == selected }
    }
    func highlight(_ post: Post) -> Bool {
        authors.first { $0.id == post.handle.lowercased() }?.matches(post.text) ?? false
    }
    mutating func merge(_ incoming: [Post]) {
        var seen = Set<String>(), counts = [String:Int]()
        let keep = Set(authors.map(\.id))
        posts = (incoming + posts).filter { keep.contains($0.handle.lowercased()) && seen.insert($0.id).inserted }
            .sorted { $0.date > $1.date }.filter {
                let key = $0.handle.lowercased()
                counts[key, default: 0] += 1
                return counts[key]! <= 16
            }
        if !keep.contains(selected) { selected = "" }
    }
    static var example: Feed {
        Feed(authors: [Author(handle: "RelayLab", words: "new model, reset"), Author(handle: "NightSky", words: "")],
             posts: [Post(id: "1", handle: "RelayLab", name: "Relay Lab", text: "A new model is rolling out today. Limits reset at noon.", date: Date(), avatar: nil, photo: nil),
                     Post(id: "2", handle: "NightSky", name: "Night Sky", text: "The first light over the ridge.", date: Date().addingTimeInterval(-3600), avatar: nil, photo: nil)], updated: Date())
    }
}

final class RSS: NSObject, XMLParserDelegate {
    private var inItem = false, channel = "", field = "", values = [String:String]()
    private var avatar: URL?
    private var entries = [Post]()
    private let handle: String
    private let formatter = DateFormatter()
    init(_ handle: String) {
        self.handle = handle
        super.init()
        formatter.locale = Locale(identifier: "en_US_POSIX")
        formatter.dateFormat = "EEE, dd MMM yyyy HH:mm:ss Z"
    }
    func parse(_ data: Data) -> [Post] {
        guard Author.valid(handle), data.count <= 800000, let xml = String(data: data, encoding: .utf8),
              !xml.contains("<!DOCTYPE"), !xml.contains("<!ENTITY") else { return [] }
        let parser = XMLParser(data: data)
        parser.delegate = self
        return parser.parse() ? entries : []
    }
    func parser(_ parser: XMLParser, didStartElement name: String, namespaceURI: String?, qualifiedName: String?, attributes: [String:String]) {
        field = ""
        if name == "item" { inItem = true; values = [:] }
    }
    func parser(_ parser: XMLParser, foundCharacters string: String) { field += string }
    func parser(_ parser: XMLParser, foundCDATA data: Data) { field += String(decoding: data, as: UTF8.self) }
    func parser(_ parser: XMLParser, didEndElement name: String, namespaceURI: String?, qualifiedName: String?) {
        let value = field.trimmingCharacters(in: .whitespacesAndNewlines)
        if !inItem {
            if name == "title" { channel = value.components(separatedBy: " / @").first ?? handle }
            if name == "url", value.hasPrefix("https://pbs.twimg.com/profile_images/") {
                avatar = URL(string: value.replacingOccurrences(of: "_400x400.", with: "_bigger."))
            }
            return
        }
        guard name == "item" else { values[name] = value; return }
        inItem = false
        guard let link = URL(string: values["link"] ?? ""), let date = formatter.date(from: values["pubDate"] ?? "") else { return }
        let parts = link.path.split(separator: "/")
        guard parts.count >= 3, parts[0].lowercased() == handle.lowercased(), parts[1] == "status",
              parts[2].range(of: #"^[0-9]{1,20}$"#, options: .regularExpression) != nil else { return }
        let title = values["title"] ?? ""
        guard !title.hasPrefix("RT by @"), !title.hasPrefix("R to @") else { return }
        let html = values["description"] ?? ""
        let photo = html.range(of: #"https://pbs\.twimg\.com/(media|[a-z_]+video_thumb)/[A-Za-z0-9_./-]+"#, options: .regularExpression)
            .flatMap { URL(string: String(html[$0]) + "?name=small&format=jpg") }
        entries.append(Post(id: String(parts[2]), handle: handle, name: channel.isEmpty ? handle : channel,
                            text: title.isEmpty ? "Open media on X" : String(title.prefix(750)), date: date, avatar: avatar, photo: photo))
    }
}
