import SwiftUI
import WidgetKit

@main
struct OrbitApp: App {
    var body: some Scene {
        WindowGroup { Home().preferredColorScheme(.dark) }
    }
}

struct Home: View {
    @Environment(\.scenePhase) private var scene
    @State private var feed = Store.read()
    @State private var draft = [Author]()
    @State private var editing = false
    @State private var loading = false
    @State private var pull: CGFloat = 0
    @State private var armed = false
    @State private var handle = ""
    @State private var error = ""
    private let threshold: CGFloat = 72
    private func save() {
        Store.save(feed)
        WidgetCenter.shared.reloadTimelines(ofKind:"OrbitFeed")
    }
    private func refresh() {
        guard !loading,!feed.authors.isEmpty else { return }
        loading = true
        Task {
            feed = await Store.refresh()
            loading = false
            WidgetCenter.shared.reloadTimelines(ofKind:"OrbitFeed")
        }
    }
    private func pick(_ id: String) {
        feed.selected = id
        feed.menu = false
        save()
    }
    private func add() {
        let name = handle.trimmingCharacters(in:.whitespacesAndNewlines).trimmingCharacters(in:CharacterSet(charactersIn:"@"))
        guard Author.valid(name),draft.count<6,!draft.contains(where:{$0.id==name.lowercased()}) else {
            error = "Choose a unique handle, up to six per feed."; return
        }
        draft.append(Author(handle:name,words:""))
        handle = ""; error = ""
    }
    private var editor: some View {
        NavigationStack {
            Form {
                Section("Accounts") {
                    HStack {
                        TextField("@handle",text:$handle).textInputAutocapitalization(.never).autocorrectionDisabled().onSubmit(add)
                        Button("Add",action:add).disabled(handle.isEmpty)
                    }
                    if !error.isEmpty { Text(error).foregroundStyle(.red) }
                    ForEach($draft) { $author in
                        VStack(alignment:.leading) {
                            Text("@"+author.handle).bold()
                            TextField("Words, separated by commas",text:$author.words)
                                .onChange(of:author.words) { _,value in
                                    if value.count>400 { author.words = String(value.prefix(400)) }
                                }
                        }
                    }.onDelete { draft.remove(atOffsets:$0) }
                }
                Text("Public handles are sent to nitter.netbub.com or nitter.mizuki.st. Images load from pbs.twimg.com. Keywords stay on your device. Swipe left to remove an account.")
            }.navigationTitle("Accounts")
                .toolbar {
                    ToolbarItem(placement:.cancellationAction) { Button("Cancel"){editing=false} }
                    ToolbarItem(placement:.confirmationAction) {
                        Button("Save"){
                            if !handle.isEmpty { add(); if !handle.isEmpty { return } }
                            feed.authors=draft; feed.merge([]); feed.menu=false;feed.failed=[]
                            if draft.isEmpty { feed.updated=nil }
                            save();editing=false;refresh()
                        }
                    }
                }
        }
    }
    private func card(_ post: Post) -> some View {
        Link(destination:post.link) {
            VStack(alignment:.leading,spacing:10) {
                HStack {
                    AsyncImage(url:post.avatar) { image in image.resizable().scaledToFill() }
                        placeholder: { Text(String(post.name.prefix(1))).foregroundStyle(.black).bold() }
                        .frame(width:28,height:28).background(feed.accent(post)).clipShape(Circle())
                    Text(post.name).fontWeight(.semibold).foregroundStyle(feed.accent(post))
                    Spacer()
                    Text(post.date,style:.relative).font(.caption).foregroundStyle(.secondary)
                }
                Text(post.text).multilineTextAlignment(.leading)
                if let url=post.photo {
                    AsyncImage(url:url) { image in image.resizable().scaledToFit().clipShape(RoundedRectangle(cornerRadius:12)) }
                        placeholder: { Color.clear.frame(height:1) }
                }
            }.padding(16).background(Color.white.opacity(0.08),in:RoundedRectangle(cornerRadius:20))
                .overlay(RoundedRectangle(cornerRadius:20).stroke(feed.highlight(post) ? Color.red : Color.clear,lineWidth:2))
        }.buttonStyle(.plain)
    }
    private var stream: some View {
        ScrollView {
            LazyVStack(spacing:14) {
                if !feed.failed.isEmpty { Text("No fresh data for "+feed.failed.joined(separator:", ")).foregroundStyle(.orange) }
                ForEach(feed.visible) { post in card(post) }
            }.padding(16)
        }
        .scrollBounceBehavior(.always)
        .onScrollGeometryChange(for:CGFloat.self) { g in max(0,-g.contentOffset.y-g.contentInsets.top) }
            action: { _,distance in pull=distance }
        .onScrollPhaseChange { _,phase in
            if phase == .interacting { armed=true }
            if armed && (phase == .decelerating || phase == .idle || phase == .animating) {
                armed=false
                if pull>=threshold { refresh() }
            }
        }
        .overlay(alignment:.top) {
            if loading || pull>4 {
                NewLoader().frame(maxWidth:.infinity).frame(height:loading ? 62 : min(pull,62))
                    .background(.ultraThinMaterial,in:RoundedRectangle(cornerRadius:16))
                    .clipped().padding(.horizontal,16).allowsHitTesting(false)
            }
        }
    }
    var body: some View {
        NavigationStack {
            VStack(spacing:12) {
                HStack {
                    Menu {
                        Button("All accounts"){ pick("") }
                        ForEach(feed.authors) { a in Button("@"+a.handle){pick(a.id)} }
                    } label: { Label(feed.selected.isEmpty ? "Accounts" : "@"+feed.selected,systemImage:"chevron.down") }
                    Spacer()
                    Button(action:refresh) {
                        if let date=feed.updated { Text(date,style:.time) } else { Image(systemName:"arrow.clockwise") }
                    }.disabled(loading || feed.authors.isEmpty)
                    Button { draft=feed.authors;error="";handle="";editing=true } label: { Image(systemName:"plus.circle.fill").font(.title) }.disabled(loading)
                }.padding(.horizontal)
                if feed.authors.isEmpty {
                    ContentUnavailableView("Build your feed",systemImage:"person.2",description:Text("Tap + to add public X accounts and keywords."))
                } else { stream.id(feed.selected) }
            }.navigationTitle("OrbitFeed").sheet(isPresented:$editing){ editor }
        }.tint(.mint).onChange(of:scene) { _,value in if value == .active && !loading { feed=Store.read() } }
        #if DEBUG && targetEnvironment(simulator)
        .overlay {
            if ProcessInfo.processInfo.arguments.contains("--demo") {
                VStack(spacing:18) {
                    Text("OrbitFeed").font(.largeTitle.bold())
                    NewLoader()
                    WidgetFace(feed:.example,large:true).frame(height:300).padding()
                        .background(Color.white.opacity(0.06),in:RoundedRectangle(cornerRadius:22))
                }.padding().frame(maxWidth:.infinity,maxHeight:.infinity).background(Color.black)
                    .task {
                        // Exercise the same intents used by the home screen on a clean simulator.
                        guard Store.read().authors.isEmpty else { return }
                        Store.save(.example)
                        do {
                            _ = try await CycleAuthor().perform()
                            guard Store.read().menu else { return }
                            _ = try await PickAuthor("nightSky".lowercased()).perform()
                            let filtered = Store.read()
                            guard !filtered.menu, filtered.visible.map({ $0.id }) == ["2"] else { return }
                            _ = try await PickAuthor("*").perform()
                            guard Store.read().visible.count == 2 else { return }
                            Store.save(Feed())
                            try Data("passed".utf8).write(to: URL.documentsDirectory.appending(path:"picker-result"))
                        } catch { print(error) }
                    }
            }
        }
        #endif
    }
}
