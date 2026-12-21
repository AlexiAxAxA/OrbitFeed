// From Uiverse.io by SelfMadeSystem - https://uiverse.io/SelfMadeSystem/pretty-treefrog-77
// MIT License, Copyright (c) SelfMadeSystem (SelfMadeSystem)
import SwiftUI

struct NewLoader: View {
    @Environment(\.accessibilityReduceMotion) private var reduced
    static let glyphs: [Path] = {
        var n = Path(), e = Path(), w = Path()
        n.move(to: CGPoint(x: 8,y: 55)); n.addLine(to: CGPoint(x: 8,y: 12))
        n.addLine(to: CGPoint(x: 8,y: 31))
        n.addCurve(to: CGPoint(x: 54,y: 31),control1: CGPoint(x: 10,y: 2),control2: CGPoint(x: 54,y: 1))
        n.addLine(to: CGPoint(x: 54,y: 55))
        e.move(to: CGPoint(x: 9,y: 32)); e.addLine(to: CGPoint(x: 55,y: 32))
        e.addCurve(to: CGPoint(x: 9,y: 32),control1: CGPoint(x: 54,y: 1),control2: CGPoint(x: 9,y: 1))
        e.addCurve(to: CGPoint(x: 52,y: 49),control1: CGPoint(x: 9,y: 56),control2: CGPoint(x: 34,y: 63))
        w.move(to: CGPoint(x: 4,y: 12))
        for (x,y) in [(17,54),(32,20),(47,54),(60,12)] { w.addLine(to: CGPoint(x:x,y:y)) }
        return [n,e,w]
    }()
    private func color(_ v: Int) -> Color {
        Color(red:Double(v >> 16)/255,green:Double((v >> 8)&255)/255,blue:Double(v&255)/255)
    }
    var body: some View {
        TimelineView(.animation(minimumInterval: 1.0/30,paused: reduced)) { tick in
            Canvas { ctx,size in
                let t = reduced ? 0.0 : tick.date.timeIntervalSinceReferenceDate.truncatingRemainder(dividingBy:8)
                let s = t.truncatingRemainder(dividingBy:2)
                let q = (1-cos(.pi*s))/2
                let angle = -1.5 * Double.pi * (floor(t/2)+(s<1 ? q : 1))
                let scale = min(size.width/208,size.height/64)
                ctx.translateBy(x:(size.width-208*scale)/2,y:(size.height-64*scale)/2)
                ctx.scaleBy(x:scale,y:scale)
                for i in 0..<3 {
                    let colors = [[0x973BED,0x007CFF],[0xFFC800,0xFF00FF],[0x00E0ED,0x00DA72]][i]
                    let a = i == 1 ? angle : 0
                    let x = 30*sin(a), y = 30*cos(a)
                    let gradient = Gradient(colors:colors.map(color))
                    let ink = GraphicsContext.Shading.linearGradient(gradient,startPoint:CGPoint(x:32-x,y:32+y),endPoint:CGPoint(x:32+x,y:32-y))
                    let length: CGFloat = [157,162,165][i]
                    let fraction = reduced ? 1 : (i == 1 ? 0.75 : 0.997)*(1-q)
                    let phase = CGFloat((365-180*s)/360)*length
                    let style = StrokeStyle(lineWidth: i==1 ? 10 : 8,lineCap:.round,lineJoin:.round,
                        dash:reduced ? [] : [max(0.01,length*fraction),max(0.01,length*(1-fraction))],dashPhase:phase)
                    ctx.stroke(Self.glyphs[i],with:ink,style:style)
                    ctx.translateBy(x:72,y:0)
                }
            }
        }.frame(width:110,height:36).accessibilityLabel("Checking for new posts")
    }
}
