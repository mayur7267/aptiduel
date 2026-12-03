import AppCore
import DesignSystem
import SwiftUI

// Soft 3D toy icons for the games, drawn in code so they stay sharp at
// any size: a dartboard, a round table with friends, a light bulb and a
// padlock. Shading is radial gradients plus a white highlight, like clay.

private func sphere(_ c: Color, _ size: CGFloat, light: UnitPoint = UnitPoint(x: 0.35, y: 0.28)) -> RadialGradient {
    RadialGradient(colors: [c.mix(.white, 0.5), c, c.mix(.black, 0.38)], center: light, startRadius: 0, endRadius: size * 0.75)
}

private struct Shine: View {
    let size: CGFloat
    var body: some View {
        Ellipse().fill(Color.white.opacity(0.7))
            .frame(width: size * 0.28, height: size * 0.15)
            .rotationEffect(.degrees(-28))
            .blur(radius: size * 0.02)
    }
}

private struct FloorShadow: View {
    let width: CGFloat
    var body: some View {
        Ellipse().fill(Color.black.opacity(0.42)).frame(width: width, height: width * 0.22).blur(radius: width * 0.07)
    }
}

struct ClayDartboard: View {
    var size: CGFloat = 76

    var body: some View {
        let rings: [(CGFloat, Color)] = [(1, Color(hex: "ff5a6e")), (0.74, Color(hex: "fff1dc")), (0.5, Color(hex: "ff5a6e")), (0.24, Color(hex: "ffd66b"))]
        ZStack {
            FloorShadow(width: size * 0.7).offset(y: size * 0.42)
            Circle().fill(Color(hex: "9e2a3a")).frame(width: size * 0.84).offset(y: size * 0.05)
            ForEach(Array(rings.enumerated()), id: \.offset) { _, ring in
                Circle().fill(sphere(ring.1, size * ring.0 * 0.84)).frame(width: size * 0.84 * ring.0)
            }
            Shine(size: size).offset(x: -size * 0.17, y: -size * 0.24)
            // The dart, stuck in the middle from the top right.
            ZStack {
                Capsule().fill(LinearGradient(colors: [Color(hex: "f4f6fb"), Color(hex: "9aa3b8")], startPoint: .top, endPoint: .bottom))
                    .frame(width: size * 0.07, height: size * 0.42)
                Triangle().fill(LinearGradient(colors: [Theme.lime.lighter, Theme.lime, Theme.limePop], startPoint: .leading, endPoint: .trailing))
                    .frame(width: size * 0.22, height: size * 0.16)
                    .rotationEffect(.degrees(180))
                    .offset(y: -size * 0.21)
            }
            .rotationEffect(.degrees(40))
            .offset(x: size * 0.13, y: -size * 0.16)
            .shadow(color: .black.opacity(0.3), radius: 3, x: -2, y: 3)
        }
        .frame(width: size, height: size)
    }
}

struct ClayTable: View {
    var size: CGFloat = 76

    var body: some View {
        let wood = Color(hex: "c98a55")
        ZStack {
            FloorShadow(width: size * 0.86).offset(y: size * 0.3)
            ClayBall(color: Theme.violet, size: size * 0.26, floor: false).offset(x: -size * 0.2, y: -size * 0.2)
            ClayBall(color: Theme.cyan, size: size * 0.26, floor: false).offset(x: size * 0.2, y: -size * 0.2)
            Ellipse().fill(wood.darker).frame(width: size * 0.78, height: size * 0.42).offset(y: size * 0.07)
            Ellipse().fill(LinearGradient(colors: [wood.mix(.white, 0.35), wood], startPoint: .top, endPoint: .bottom))
                .frame(width: size * 0.78, height: size * 0.4)
            Ellipse().stroke(Color.white.opacity(0.4), lineWidth: 1.5).frame(width: size * 0.66, height: size * 0.3)
            Text("☕️").font(.system(size: size * 0.16)).offset(y: -size * 0.02)
            ClayBall(color: Theme.lime, size: size * 0.3, floor: false).offset(x: -size * 0.3, y: size * 0.16)
            ClayBall(color: Theme.orange, size: size * 0.3, floor: false).offset(x: size * 0.3, y: size * 0.16)
        }
        .frame(width: size, height: size)
    }
}

struct ClayBulb: View {
    var size: CGFloat = 76
    var lit = true

    var body: some View {
        let glass = lit ? Color(hex: "ffd84a") : Color(hex: "4a5266")
        ZStack {
            if lit {
                Circle().fill(RadialGradient(colors: [Color(hex: "ffe680").opacity(0.75), .clear], center: .center, startRadius: 0, endRadius: size * 0.6))
                    .frame(width: size * 1.3, height: size * 1.3)
                    .offset(y: -size * 0.1)
                ForEach(0..<8, id: \.self) { i in
                    Capsule().fill(Color(hex: "ffe680"))
                        .frame(width: size * 0.04, height: size * 0.1)
                        .offset(y: -size * 0.5)
                        .rotationEffect(.degrees(Double(i) * 45))
                        .offset(y: -size * 0.1)
                }
            }
            // Screw base.
            VStack(spacing: size * 0.012) {
                ForEach(0..<3, id: \.self) { i in
                    Capsule().fill(LinearGradient(colors: [Color(hex: "e6eaf2"), Color(hex: "8d96aa")], startPoint: .top, endPoint: .bottom))
                        .frame(width: size * (0.3 - CGFloat(i) * 0.02), height: size * 0.075)
                }
                Capsule().fill(Color(hex: "3a4256")).frame(width: size * 0.12, height: size * 0.06)
            }
            .offset(y: size * 0.34)
            // Glass.
            Circle().fill(sphere(glass, size * 0.66)).frame(width: size * 0.66).offset(y: -size * 0.1)
            Path { p in
                let w = size * 0.2, y = size * 0.02
                p.move(to: CGPoint(x: -w / 2, y: y + size * 0.12))
                p.addLine(to: CGPoint(x: -w / 2, y: y))
                for k in 0..<4 { p.addLine(to: CGPoint(x: -w / 2 + w * (CGFloat(k) + 0.5) / 4, y: y + (k.isMultiple(of: 2) ? -size * 0.06 : 0))) }
                p.addLine(to: CGPoint(x: w / 2, y: y))
                p.addLine(to: CGPoint(x: w / 2, y: y + size * 0.12))
            }
            .stroke(lit ? Color(hex: "ff8a1f") : Color(hex: "2a3040"), style: StrokeStyle(lineWidth: size * 0.03, lineCap: .round, lineJoin: .round))
            .offset(x: size / 2, y: size / 2 - size * 0.12)
            .frame(width: size, height: size)
            Shine(size: size * 0.9).offset(x: -size * 0.13, y: -size * 0.28)
        }
        .frame(width: size, height: size)
    }
}

// The padlock's U-shaped shackle.
nonisolated struct Shackle: Shape {
    func path(in r: CGRect) -> Path {
        var p = Path()
        p.move(to: CGPoint(x: r.minX, y: r.maxY))
        p.addLine(to: CGPoint(x: r.minX, y: r.minY + r.width / 2))
        p.addArc(center: CGPoint(x: r.midX, y: r.minY + r.width / 2), radius: r.width / 2, startAngle: .degrees(180), endAngle: .degrees(0), clockwise: false)
        p.addLine(to: CGPoint(x: r.maxX, y: r.maxY))
        return p
    }
}

struct ShackleView: View {
    var width: CGFloat
    var height: CGFloat
    var thickness: CGFloat

    var body: some View {
        ZStack {
            Shackle().stroke(Color(hex: "5d6578"), style: StrokeStyle(lineWidth: thickness, lineCap: .round)).offset(y: thickness * 0.2)
            Shackle().stroke(LinearGradient(colors: [Color(hex: "f4f6fb"), Color(hex: "b3bccd"), Color(hex: "8a93a8")], startPoint: .leading, endPoint: .trailing),
                             style: StrokeStyle(lineWidth: thickness, lineCap: .round))
            Shackle().stroke(Color.white.opacity(0.55), style: StrokeStyle(lineWidth: thickness * 0.22, lineCap: .round))
                .padding(.horizontal, -thickness * 0.18)
                .offset(x: -thickness * 0.15, y: -thickness * 0.1)
                .blur(radius: 0.5)
        }
        .frame(width: width, height: height)
    }
}

struct ClayLock: View {
    var size: CGFloat = 76
    var open = false

    var body: some View {
        let gold = Color(hex: "ffc23d")
        ZStack {
            FloorShadow(width: size * 0.7).offset(y: size * 0.44)
            ShackleView(width: size * 0.44, height: size * 0.42, thickness: size * 0.1)
                .offset(y: -size * 0.2 - (open ? size * 0.12 : 0))
                .rotationEffect(.degrees(open ? -14 : 0), anchor: .bottomTrailing)
            ZStack {
                RoundedRectangle(cornerRadius: size * 0.16, style: .continuous).fill(gold.darker).offset(y: size * 0.05)
                RoundedRectangle(cornerRadius: size * 0.16, style: .continuous)
                    .fill(LinearGradient(colors: [gold.mix(.white, 0.4), gold, gold.mix(.black, 0.15)], startPoint: .topLeading, endPoint: .bottomTrailing))
                Capsule().fill(Color.white.opacity(0.45)).frame(width: size * 0.44, height: size * 0.07).offset(y: -size * 0.17).blur(radius: 0.6)
                VStack(spacing: -size * 0.01) {
                    Circle().fill(Color(hex: "5a3a10")).frame(width: size * 0.13)
                    Triangle().fill(Color(hex: "5a3a10")).frame(width: size * 0.09, height: size * 0.12).rotationEffect(.degrees(180))
                }
                .offset(y: size * 0.03)
            }
            .frame(width: size * 0.7, height: size * 0.5)
            .offset(y: size * 0.14)
        }
        .frame(width: size, height: size)
    }
}

// A treasure chest; `open` lifts the lid and lets the gold glow out.
struct ClayChest: View {
    var size: CGFloat = 76
    var open = false

    var body: some View {
        let wood = Color(hex: "b8703a"), gold = Color(hex: "ffc23d")
        let woodFill = LinearGradient(colors: [wood.mix(.white, 0.3), wood.mix(.black, 0.15)], startPoint: .top, endPoint: .bottom)
        let band = LinearGradient(colors: [gold.mix(.white, 0.45), gold.mix(.black, 0.15)], startPoint: .topLeading, endPoint: .bottomTrailing)
        ZStack {
            FloorShadow(width: size * 0.76).offset(y: size * 0.44)
            if open {
                Circle().fill(RadialGradient(colors: [Color(hex: "fff3a0"), Color(hex: "ffd84a").opacity(0)], center: .center, startRadius: 0, endRadius: size * 0.42))
                    .frame(width: size * 0.84).offset(y: -size * 0.06)
            }
            // Box.
            RoundedRectangle(cornerRadius: size * 0.1).fill(wood.darker).frame(width: size * 0.76, height: size * 0.44).offset(y: size * 0.2)
            RoundedRectangle(cornerRadius: size * 0.1).fill(woodFill).frame(width: size * 0.76, height: size * 0.44).offset(y: size * 0.16)
            Rectangle().fill(band).frame(width: size * 0.12, height: size * 0.44).offset(y: size * 0.16)
            if open {
                ForEach(0..<4, id: \.self) { i in
                    Circle().fill(band).frame(width: size * 0.14).offset(x: size * (-0.2 + CGFloat(i) * 0.13), y: -size * (0.08 + (i % 2 == 0 ? 0 : 0.05)))
                }
            }
            // Lid.
            ZStack {
                UnevenRoundedRectangle(topLeadingRadius: size * 0.3, bottomLeadingRadius: 2, bottomTrailingRadius: 2, topTrailingRadius: size * 0.3)
                    .fill(wood.darker).offset(y: size * 0.03)
                UnevenRoundedRectangle(topLeadingRadius: size * 0.3, bottomLeadingRadius: 2, bottomTrailingRadius: 2, topTrailingRadius: size * 0.3)
                    .fill(woodFill)
                Rectangle().fill(band).frame(width: size * 0.12)
                Capsule().fill(Color.white.opacity(0.35)).frame(width: size * 0.52, height: size * 0.05).offset(y: -size * 0.07)
            }
            .frame(width: size * 0.76, height: size * 0.3)
            .rotationEffect(.degrees(open ? -24 : 0), anchor: .bottomLeading)
            .offset(y: -size * 0.19)
            .animation(.spring(response: 0.4, dampingFraction: 0.5), value: open)
            // Lock plate.
            RoundedRectangle(cornerRadius: size * 0.04).fill(band).frame(width: size * 0.18, height: size * 0.16).offset(y: -size * 0.02)
            Circle().fill(Color(hex: "5a3a10")).frame(width: size * 0.05).offset(y: -size * 0.03)
        }
        .frame(width: size, height: size)
    }
}

// A word tile sliced in two by a blade.
struct ClaySlice: View {
    var size: CGFloat = 76

    nonisolated private struct Half: Shape {
        let left: Bool
        func path(in r: CGRect) -> Path {
            var p = Path()
            if left {
                p.move(to: .zero); p.addLine(to: CGPoint(x: r.width * 0.62, y: 0))
                p.addLine(to: CGPoint(x: r.width * 0.38, y: r.height)); p.addLine(to: CGPoint(x: 0, y: r.height))
            } else {
                p.move(to: CGPoint(x: r.width * 0.62, y: 0)); p.addLine(to: CGPoint(x: r.width, y: 0))
                p.addLine(to: CGPoint(x: r.width, y: r.height)); p.addLine(to: CGPoint(x: r.width * 0.38, y: r.height))
            }
            p.closeSubpath()
            return p
        }
    }

    var body: some View {
        let pink = Color(hex: "ff8ad1")
        let tile = Text("Aa").font(.display(size * 0.24, .heavy)).foregroundStyle(Theme.ink)
            .frame(width: size * 0.8, height: size * 0.42)
            .clay(pink, radius: size * 0.13, depth: size * 0.05)
        ZStack {
            FloorShadow(width: size * 0.72).offset(y: size * 0.42)
            tile.mask(Half(left: true).padding(-size * 0.2)).rotationEffect(.degrees(-6)).offset(x: -size * 0.05, y: size * 0.04)
            tile.mask(Half(left: false).padding(-size * 0.2)).rotationEffect(.degrees(7)).offset(x: size * 0.06, y: -size * 0.03)
            Capsule().fill(LinearGradient(colors: [.white.opacity(0), .white], startPoint: .bottom, endPoint: .top))
                .frame(width: size * 0.05, height: size * 1.05)
                .rotationEffect(.degrees(35))
                .shadow(color: .white.opacity(0.7), radius: 4)
        }
        .frame(width: size, height: size)
    }
}

// The icon for each game, on a soft clay tile.
struct GameIcon: View {
    let game: MiniGame
    var size: CGFloat = 76
    var color: Color

    var body: some View {
        ZStack {
            switch game {
            case .dartRange: ClayDartboard(size: size * 0.82)
            case .seatThem: ClayTable(size: size * 0.86)
            case .codeRunner: ClayChest(size: size * 0.84)
            case .wordSlice: ClaySlice(size: size * 0.84)
            case .crackLock: ClayLock(size: size * 0.84)
            }
        }
        .frame(width: size, height: size)
        .background(ClayBackground(color: color, radius: size * 0.29, depth: size * 0.07))
    }
}
