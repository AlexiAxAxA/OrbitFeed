import Foundation

let author = Author(handle: "RelayLab", words: "new, reset, c++")
precondition(author.matches("NEW!") && author.matches("C++") && !author.matches("news"))
precondition(!Author.valid("../invalid"))
let item = """
<item><title>New release</title><link>https://example.org/relaylab/status/123#m</link>
<pubDate>Fri, 18 Dec 2026 20:15:00 GMT</pubDate>
<description><![CDATA[<img src="https://pbs.twimg.com/media/photo.jpg">]]></description></item>
"""
let xml = "<rss><channel><title>Relay Lab / @RelayLab</title>" + item + item.replacingOccurrences(of: "relaylab", with: "other") + "</channel></rss>"
let posts = RSS(author.handle).parse(Data(xml.utf8))
precondition(posts.count == 1 && posts[0].name == "Relay Lab")
precondition(posts[0].link.absoluteString == "https://x.com/RelayLab/status/123")
precondition(posts[0].photo?.host == "pbs.twimg.com")
var feed = Feed(authors: [author])
feed.merge(posts + posts)
precondition(feed.visible.count == 1 && feed.highlight(feed.posts[0]))
feed.authors = []
feed.merge([])
precondition(feed.posts.isEmpty)
print("Feed tests passed")
