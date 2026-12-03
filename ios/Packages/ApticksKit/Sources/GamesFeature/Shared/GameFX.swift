import DesignSystem
import SwiftUI
import UIKit

// Effects shared by the mind games: confetti, a starburst sticker, points
// that float up, a screen shake and the soft 3D clay look.

// Confetti that bursts from a point and falls. Fires each time `trigger` changes.
struct ConfettiBurst: View {
    var trigger: Int
    var count = 34
    var power: CGFloat = 1
    var colors: [Color] = [Theme.lime, Theme.orange, Theme.violet, Theme.cyan, Color(hex: "ffd66b"), Color(hex: "ff8ad1")]

    private struct Piece {
        let vx, vy, spin, size: CGFloat
        let color: Color
        let round: Bool
    }

    @State private var pieces: [Piece] = []
    @State private var start: Date?
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        TimelineView(.animation(paused: start == nil)) { tl in
            Canvas { ctx, size in
                guard let start else { return }
                let t = CGFloat(tl.date.timeIntervalSince(start))
                guard t < 1.6 else { return }
                let o = CGPoint(x: size.width / 2, y: size.height / 2)
                for p in pieces {
                    let x = o.x + p.vx * t, y = o.y + p.vy * t + 900 * t * t
                    var c = ctx
                    c.opacity = Double(max(0, 1 - max(0, t - 0.9) / 0.7))
                    c.translateBy(x: x, y: y)
                    c.rotate(by: .degrees(Double(p.spin * t)))
                    let r = CGRect(x: -p.size / 2, y: -p.size / 2, width: p.size, height: p.round ? p.size : p.size * 1.8)
                    c.fill(p.round ? Path(ellipseIn: r) : Path(roundedRect: r, cornerRadius: 1.5), with: .color(p.color))
                }
            }
        }
        .allowsHitTesting(false)
        .onChange(of: trigger) { _, _ in
            guard !reduceMotion else { return }
            pieces = (0..<count).map { _ in
                let a = CGFloat.random(in: -.pi ... 0) // upwards half
                let v = CGFloat.random(in: 260...620) * power
                return Piece(vx: cos(a) * v, vy: sin(a) * v - 120, spin: .random(in: -720...720), size: .random(in: 6...11),
                             color: colors.randomElement()!, round: Bool.random())
            }
            start = Date()
            Task { try? await Task.sleep(for: .seconds(1.7)); start = nil }
        }
    }
}

// A comic starburst with a word on it.
nonisolated struct Starburst: Shape {
    var spikes = 14
    func path(in rect: CGRect) -> Path {
        var p = Path()
        let c = CGPoint(x: rect.midX, y: rect.midY), r = min(rect.width, rect.height) / 2
        for i in 0..<(spikes * 2) {
            let a = CGFloat(i) / CGFloat(spikes * 2) * 2 * .pi - .pi / 2
            let rr = i.isMultiple(of: 2) ? r : r * 0.74
            let pt = CGPoint(x: c.x + cos(a) * rr, y: c.y + sin(a) * rr)
            i == 0 ? p.move(to: pt) : p.addLine(to: pt)
        }
        p.closeSubpath()
        return p
    }
}

struct BurstSticker: View {
    let text: String
    var fill: Color = Color(hex: "ffd66b")
    var size: CGFloat = 130

    var body: some View {
        ZStack {
            Starburst().fill(fill.darker).offset(y: 6)
            Starburst().fill(RadialGradient(colors: [fill.mix(.white, 0.45), fill, fill.mix(.black, 0.18)],
                                            center: UnitPoint(x: 0.4, y: 0.3), startRadius: 0, endRadius: size * 0.6))
            Starburst().stroke(Color.white.opacity(0.35), lineWidth: 1.5)
            Text(text)
                .font(.display(size * 0.14, .heavy))
                .multilineTextAlignment(.center)
                .foregroundStyle(Theme.ink)
                .padding(size * 0.2)
                .minimumScaleFactor(0.6)
        }
        .frame(width: size, height: size)
        .compositingGroup()
        .shadow(color: .black.opacity(0.4), radius: 10, y: 8)
    }
}

// Big outlined text, like a score popping out of a hit.
struct PopText: View {
    let text: String
    var color: Color = Theme.lime
    var size: CGFloat = 28

    var body: some View {
        ZStack {
            Text(text).font(.display(size, .heavy)).foregroundStyle(Theme.ink).offset(x: 3, y: 3)
            Text(text).font(.display(size, .heavy)).foregroundStyle(color)
        }
        .fixedSize()
    }
}

// Shakes its content side to side when `trigger` changes.
nonisolated struct ShakeEffect: GeometryEffect {
    var travel: CGFloat = 7
    var animatableData: CGFloat
    func effectValue(size: CGSize) -> ProjectionTransform {
        ProjectionTransform(CGAffineTransform(translationX: travel * sin(animatableData * .pi * 6) * (1 - min(1, animatableData)), y: 0))
    }
}

// Soft 3D "clay" pieces: a glossy top, a gentle shade at the bottom, a
// thick rounded underside and a soft shadow. Every panel, chip and button
// in the games uses it, so they look like toys you could pick up.
extension Color {
    // Blends towards another colour (t from 0 to 1).
    func mix(_ other: Color, _ t: Double) -> Color {
        var r1: CGFloat = 0, g1: CGFloat = 0, b1: CGFloat = 0, a1: CGFloat = 0
        var r2: CGFloat = 0, g2: CGFloat = 0, b2: CGFloat = 0, a2: CGFloat = 0
        UIColor(self).getRed(&r1, green: &g1, blue: &b1, alpha: &a1)
        UIColor(other).getRed(&r2, green: &g2, blue: &b2, alpha: &a2)
        let t = CGFloat(t)
        return Color(red: r1 + (r2 - r1) * t, green: g1 + (g2 - g1) * t, blue: b1 + (b2 - b1) * t, opacity: a1)
    }
    var lighter: Color { mix(.white, 0.32) }
    var darker: Color { mix(.black, 0.4) }
}

struct ClayBackground: View {
    let color: Color
    var radius: CGFloat = 16
    var depth: CGFloat = 6
    var gloss = true

    var body: some View {
        let shape = RoundedRectangle(cornerRadius: radius, style: .continuous)
        ZStack {
            shape.fill(color.darker).offset(y: depth)
            shape.fill(LinearGradient(colors: [color.lighter, color, color.mix(.black, 0.1)], startPoint: .top, endPoint: .bottom))
            // A soft shade pooling at the bottom edge.
            shape.stroke(Color.black.opacity(0.28), lineWidth: 8).blur(radius: 5).offset(y: -2).mask(shape)
            // Light catching the top rim.
            shape.strokeBorder(LinearGradient(colors: [.white.opacity(0.6), .white.opacity(0)], startPoint: .top, endPoint: .center), lineWidth: 1.6)
            if gloss {
                Capsule().fill(LinearGradient(colors: [.white.opacity(0.5), .white.opacity(0.05)], startPoint: .top, endPoint: .bottom))
                    .frame(height: max(4, min(radius * 0.7, 14)))
                    .padding(.horizontal, radius * 0.75)
                    .padding(.top, 4)
                    .frame(maxHeight: .infinity, alignment: .top)
                    .blur(radius: 0.6)
            }
        }
        .compositingGroup()
        .shadow(color: .black.opacity(0.38), radius: 10, y: depth + 5)
    }
}

extension View {
    // A clay panel behind the content. (The name stays from the first,
    // flat version; `shadow` and `border` no longer change anything.)
    func chunky(_ fill: Color, radius: CGFloat = 16, shadow: Color = .black, border: Color = Theme.ink, depth: CGFloat = 5) -> some View {
        background(ClayBackground(color: fill, radius: radius, depth: depth, gloss: false))
    }

    func clay(_ fill: Color, radius: CGFloat = 16, depth: CGFloat = 6, gloss: Bool = true) -> some View {
        background(ClayBackground(color: fill, radius: radius, depth: depth, gloss: gloss))
    }
}

// A clay button that squashes down when pressed.
struct ClayButtonStyle: ButtonStyle {
    var color: Color = Theme.lime
    var foreground: Color = Theme.ink
    var radius: CGFloat = 18
    var height: CGFloat = 58
    var fullWidth = true
    var size: CGFloat = 18

    func makeBody(configuration: Configuration) -> some View {
        let down = configuration.isPressed
        configuration.label
            .font(.display(size, .heavy))
            .foregroundStyle(foreground)
            .lineLimit(1)
            .fixedSize(horizontal: !fullWidth, vertical: false)
            .padding(.horizontal, fullWidth ? 20 : 12)
            .frame(maxWidth: fullWidth ? .infinity : nil, minHeight: height)
            .background(ClayBackground(color: color, radius: radius, depth: down ? 2 : 6))
            .offset(y: down ? 4 : 0)
            .scaleEffect(down ? 0.98 : 1)
            .animation(.spring(response: 0.18, dampingFraction: 0.55), value: down)
    }
}

// A glossy clay sphere with a soft shadow on the floor.
struct ClayBall: View {
    let color: Color
    var size: CGFloat = 48
    var floor = true

    var body: some View {
        ZStack {
            if floor {
                Ellipse().fill(Color.black.opacity(0.4))
                    .frame(width: size * 0.8, height: size * 0.22)
                    .blur(radius: size * 0.06)
                    .offset(y: size * 0.48)
            }
            Circle().fill(RadialGradient(colors: [color.mix(.white, 0.5), color, color.mix(.black, 0.42)],
                                         center: UnitPoint(x: 0.34, y: 0.28), startRadius: 0, endRadius: size * 0.78))
            Circle().stroke(color.mix(.black, 0.5).opacity(0.45), lineWidth: size * 0.08).blur(radius: size * 0.05).mask(Circle())
            Ellipse().fill(Color.white.opacity(0.75))
                .frame(width: size * 0.3, height: size * 0.17)
                .rotationEffect(.degrees(-28))
                .blur(radius: size * 0.025)
                .offset(x: -size * 0.16, y: -size * 0.24)
        }
        .frame(width: size, height: size)
    }
}

// The top bar every mind game shares: close, title, and a slot on the right.
struct GameTopBar<Trailing: View>: View {
    let title: String
    let onClose: () -> Void
    @ViewBuilder var trailing: Trailing

    var body: some View {
        HStack {
            CloseButton("Leave game", action: onClose)
            Spacer()
            Text(title).font(.display(17, .heavy)).foregroundStyle(Theme.text)
            Spacer()
            trailing.frame(minWidth: 44)
        }
        .padding(.horizontal, 16)
    }
}

// Remembers a game's best score or time on this device.
enum GameRecords {
    static func best(_ key: String) -> Int? {
        let v = UserDefaults.standard.integer(forKey: "games.best.\(key)")
        return v == 0 ? nil : v
    }

    // Saves when it beats the record. Higher is better unless `lowerWins`.
    @discardableResult
    static func submit(_ key: String, _ value: Int, lowerWins: Bool = false) -> Bool {
        let old = best(key)
        let better = old.map { lowerWins ? value < $0 : value > $0 } ?? true
        if better { UserDefaults.standard.set(value, forKey: "games.best.\(key)") }
        return better
    }
}
