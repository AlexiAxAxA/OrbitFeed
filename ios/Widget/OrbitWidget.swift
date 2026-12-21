import SwiftUI
import WidgetKit

struct Entry: TimelineEntry {
    let date: Date
    let feed: Feed
}
struct Provider: TimelineProvider {
    func placeholder(in context: Context) -> Entry { Entry(date: Date(),feed: .example) }
    func getSnapshot(in context: Context, completion: @escaping (Entry) -> Void) {
        completion(Entry(date: Date(),feed: context.isPreview ? .example : Store.read()))
    }
    func getTimeline(in context: Context, completion: @escaping (Timeline<Entry>) -> Void) {
        Task {
            var feed = Store.read()
            if !feed.authors.isEmpty && Date().timeIntervalSince(feed.updated ?? .distantPast) >= 3500 {
                feed = await Store.refresh()
            }
            let next = Date().addingTimeInterval(3600)
            completion(Timeline(entries: [Entry(date: Date(),feed: feed)], policy: feed.authors.isEmpty ? .never : .after(next)))
        }
    }
}
struct Face: View {
    @Environment(\.widgetFamily) private var family
    let entry: Entry
    var body: some View {
        WidgetFace(feed: entry.feed,large: family == .systemLarge)
            .containerBackground(for: .widget) { Color(red: 0.045,green: 0.075,blue: 0.09) }
    }
}
@main
struct OrbitWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "OrbitFeed",provider: Provider()) { entry in Face(entry: entry) }
            .configurationDisplayName("OrbitFeed")
            .description("Watch public X accounts and highlight keywords.")
            .supportedFamilies([.systemMedium,.systemLarge])
    }
}
