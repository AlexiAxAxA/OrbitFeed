import SwiftUI
import AppIntents
import WidgetKit

struct RefreshFeed: AppIntent {
    static var title: LocalizedStringResource = "Refresh OrbitFeed"
    func perform() async throws -> some IntentResult {
        _ = await Store.refresh()
        WidgetCenter.shared.reloadTimelines(ofKind: "OrbitFeed")
        return .result()
    }
}

struct CycleAuthor: AppIntent {
    static var title: LocalizedStringResource = "Choose account"
    func perform() async throws -> some IntentResult {
        var feed = Store.read()
        feed.menu.toggle()
        Store.save(feed)
        WidgetCenter.shared.reloadTimelines(ofKind: "OrbitFeed")
        return .result()
    }
}

struct PickAuthor: AppIntent {
    static var title: LocalizedStringResource = "Show account"
    @Parameter(title: "Account") var handle: String
    init() {}
    init(_ value: String) { handle=value }
    func perform() async throws -> some IntentResult {
        var feed = Store.read()
        feed.selected = feed.authors.contains { $0.id == handle } ? handle : ""
        feed.menu = false
        Store.save(feed)
        WidgetCenter.shared.reloadTimelines(ofKind: "OrbitFeed")
        return .result()
    }
}

extension Feed {
    func accent(_ post: Post) -> Color {
        let colors: [Color] = [.mint, .orange, .cyan, .pink, .yellow, .purple]
        return colors[(authors.firstIndex { $0.id == post.handle.lowercased() } ?? 0) % colors.count]
    }
}

struct WidgetFace: View {
    let feed: Feed
    let large: Bool
    var body: some View {
        VStack(spacing: 5) {
            HStack {
                Button(intent: CycleAuthor()) {
                    HStack(spacing: 4) {
                        Text(feed.selected.isEmpty ? "All accounts" : "@"+feed.selected)
                        Image(systemName: feed.menu ? "chevron.up" : "chevron.down")
                    }
                }.lineLimit(1).foregroundStyle(.mint)
                Spacer()
                if feed.menu {
                    Button(intent: PickAuthor("*")) { Text("Show all") }
                } else {
                Button(intent: RefreshFeed()) {
                    HStack(spacing: 5) {
                        if let date = feed.updated { Text(date,style: .time) }
                        Image(systemName: "arrow.clockwise")
                    }
                }.accessibilityLabel("Refresh feed")
                }
            }.font(.caption.bold()).buttonStyle(.plain)
            if feed.menu {
                Grid(horizontalSpacing: 6,verticalSpacing: 4) {
                    ForEach(0..<((feed.authors.count+1)/2),id: \.self) { row in
                        GridRow {
                            ForEach(0..<2,id: \.self) { col in
                                let index = 2*row+col
                                if index < feed.authors.count {
                                    let account = feed.authors[index]
                                    Button(intent:PickAuthor(account.id)) {
                                        Text("@"+account.handle).lineLimit(1).minimumScaleFactor(0.7)
                                            .font(.caption.bold()).frame(maxWidth:.infinity,minHeight:26)
                                            .background(.white.opacity(0.12),in:Capsule())
                                    }.buttonStyle(.plain)
                                }
                            }
                        }
                    }
                }
            } else {
            if feed.visible.isEmpty {
                Spacer()
                Text(feed.authors.isEmpty ? "Add accounts in OrbitFeed" : "No posts yet. Tap refresh.").font(.callout)
            }
            ForEach(Array(feed.visible.prefix(large ? 3 : 1))) { post in
                Link(destination: post.link) {
                    VStack(alignment: .leading, spacing: 3) {
                        HStack {
                            Text(post.name).foregroundStyle(feed.accent(post)).bold().lineLimit(1)
                            Spacer()
                            Text(post.date,style: .date).foregroundStyle(.secondary)
                        }.font(.caption)
                        Text(post.text).font(.subheadline).lineLimit(large ? 2 : 3)
                            .frame(maxWidth: .infinity,alignment: .leading)
                    }.padding(9).background(.white.opacity(0.08),in: RoundedRectangle(cornerRadius: 13))
                        .overlay(RoundedRectangle(cornerRadius: 13).stroke(feed.highlight(post) ? Color.red : Color.clear,lineWidth: 2))
                }
            }
            }
            Spacer(minLength: 0)
        }.foregroundStyle(.white)
    }
}
