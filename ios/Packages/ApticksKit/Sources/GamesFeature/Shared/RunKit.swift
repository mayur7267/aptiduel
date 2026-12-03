import DesignSystem
import Tiko
import SwiftUI

// Tiko is the rival in every game. In the timed runs Tiko posts a
// score near your best; beat it and Tiko sulks, miss it and Tiko teases.
enum TikoRival {
    // About your best (or `start` on a first run), so there's always a race.
    static func target(_ key: String, start: Int) -> Int {
        max(2, (GameRecords.best(key) ?? start) + Int.random(in: -1...1))
    }

    static let teases = [
        "Is that all? I did that with one eye closed 😴",
        "Too slow! My snack break was longer than that 🍪",
        "Tiko 1, Human 0. Want a rematch? 😏",
        "I'd say good game… but I won 😂",
        "Don't worry, I'll go easy on you next time. Maybe 😜",
        "You blinked. I won. 👀",
    ]
    static let sulks = [
        "Hmph. Beginner's luck 😤",
        "Okay okay, you're good. Rematch?",
        "Fine. You win this one. I'm not crying, you are 😭",
        "I let you win. Obviously. 🙄",
    ]
    static let ties = ["A tie?! Next time I'm winning 😤", "Same score. Rematch to settle it?"]

    static func line(you: Int, tiko: Int, extra: [String] = []) -> String {
        if you > tiko { return sulks.randomElement()! }
        if you == tiko { return ties.randomElement()! }
        return (teases + extra).randomElement()!
    }
}

// Tiko with a speech bubble.
struct TikoSays: View {
    let text: String
    var mood: TikoMood = .giggle
    var size: CGFloat = 76

    var body: some View {
        HStack(alignment: .center, spacing: 6) {
            TikoView(mood: mood, size: size, interactive: false)
            Text(text)
                .font(.ui(14, .bold))
                .foregroundStyle(Theme.ink)
                .fixedSize(horizontal: false, vertical: true)
                .padding(.horizontal, 14).padding(.vertical, 11)
                .clay(Color(hex: "f4f1ff"), radius: 18, depth: 4)
                .overlay(alignment: .leading) {
                    Triangle().fill(Color(hex: "f4f1ff")).frame(width: 14, height: 11).rotationEffect(.degrees(90)).offset(x: -10)
                }
        }
    }
}

// "TIKO 4": Tiko's score to beat, shown during a run.
struct RivalChip: View {
    let tiko: Int
    let you: Int

    var body: some View {
        let ahead = you > tiko
        HStack(spacing: 5) {
            TikoView(mood: ahead ? .sad : .giggle, size: 22, still: true, interactive: false)
            Text("TIKO \(tiko)").font(.mono(11, .heavy)).foregroundStyle(Theme.ink)
        }
        .padding(.leading, 3).padding(.trailing, 8).padding(.vertical, 3)
        .clay(ahead ? Theme.lineStrong : Theme.violet, radius: 10, depth: 3, gloss: false)
        .opacity(ahead ? 0.75 : 1)
        .accessibilityLabel("Tiko's score to beat: \(tiko)")
    }
}

// The card before a timed run: rules, Tiko's score, START.
struct RunIntro<Icon: View>: View {
    let title: String
    let rules: [(String, String)]
    let tiko: Int
    let tikoLine: String
    let best: String?
    let ready: Bool
    let start: () -> Void
    @ViewBuilder var icon: Icon
    @Environment(\.dailyPuzzle) private var daily

    var body: some View {
        ZStack {
            Theme.ink.opacity(0.92).ignoresSafeArea()
            VStack(spacing: 14) {
                if daily != nil {
                    Text("DAILY PUZZLE · SAME FOR ALL · ONE TRY")
                        .font(.mono(12, .heavy)).tracking(0.8).foregroundStyle(Theme.ink)
                        .padding(.horizontal, 12).padding(.vertical, 6)
                        .clay(Theme.sky, radius: 10, depth: 3)
                        .rotationEffect(.degrees(-3))
                }
                icon.rotationEffect(.degrees(-6))
                Text(title).font(.display(30, .heavy)).foregroundStyle(Theme.text)
                VStack(alignment: .leading, spacing: 10) {
                    ForEach(rules, id: \.1) { icon, text in
                        HStack(spacing: 12) {
                            Text(icon).font(.system(size: 18, weight: .bold)).frame(width: 26)
                            Text(text).font(.ui(14, .semibold)).foregroundStyle(Theme.text).fixedSize(horizontal: false, vertical: true)
                            Spacer(minLength: 0)
                        }
                    }
                }
                .padding(16)
                .clay(Theme.surface, radius: 20, depth: 5, gloss: false)
                TikoSays(text: tikoLine, mood: .point, size: 62)
                if let best { Text(best).font(.ui(13, .semibold)).foregroundStyle(Theme.muted) }
                Button(ready ? "START ▶" : "Getting ready…", action: start)
                    .buttonStyle(ClayButtonStyle())
                    .disabled(!ready)
            }
            .padding(24)
        }
    }
}

// The card when the clock runs out: how you did against Tiko.
struct RunOver: View {
    let score: Int
    let tiko: Int
    let tikoLine: String
    let stats: [(String, String, Color)]
    let newBest: Bool
    let best: String?
    let again: () -> Void
    let done: () -> Void
    @State private var stamp = false
    // Today's Daily Puzzle: one try, so the end card is the day's board.
    @Environment(\.dailyPuzzle) private var daily

    var body: some View {
        let won = score > tiko
        ZStack {
            Theme.ink.opacity(0.92).ignoresSafeArea()
            // Scrolls when the day's board makes it taller than the screen.
            GeometryReader { geo in
            ScrollView {
            VStack(spacing: 14) {
                Text("TIME'S UP!")
                    .font(.display(34, .heavy)).foregroundStyle(Theme.ink)
                    .padding(.horizontal, 20).padding(.vertical, 10)
                    .clay(Theme.orange, radius: 18, depth: 6)
                    .rotationEffect(.degrees(-6))
                    .scaleEffect(stamp ? 1 : 2.4)
                    .opacity(stamp ? 1 : 0)
                Text(won ? "You beat Tiko!" : score == tiko ? "Tie with Tiko!" : "Tiko wins!")
                    .font(.display(24, .heavy)).foregroundStyle(won ? Theme.lime : Theme.text)
                TikoSays(text: tikoLine, mood: won ? .sad : score == tiko ? .confused : .giggle, size: 84)
                HStack(spacing: 12) {
                    ForEach(stats, id: \.0) { label, value, color in
                        VStack(spacing: 2) {
                            Text(label).font(.ui(12, .semibold)).foregroundStyle(Theme.muted)
                            Text(value).font(.mono(26, .heavy)).foregroundStyle(color)
                        }
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 12)
                        .clay(Theme.surface, radius: 16, depth: 4, gloss: false)
                    }
                }
                if newBest {
                    Text("NEW BEST RUN").font(.mono(13, .heavy)).foregroundStyle(Theme.ink)
                        .padding(.horizontal, 12).padding(.vertical, 6)
                        .clay(Color(hex: "ffd66b"), radius: 10, depth: 3)
                        .rotationEffect(.degrees(-4))
                } else if let best {
                    Text(best).font(.ui(13, .semibold)).foregroundStyle(Theme.muted)
                }
                if let daily {
                    DailyRunResult(score: score, link: daily)
                    Button("Back to Daily set", action: daily.backToSheet).buttonStyle(ClayButtonStyle(height: 56))
                } else {
                    Button("Play again", action: again).buttonStyle(ClayButtonStyle(height: 56))
                    Button("Done", action: done).buttonStyle(ClayButtonStyle(color: Theme.raised, foreground: Theme.text, height: 50, size: 16))
                }
            }
            .padding(24)
            .frame(maxWidth: .infinity, minHeight: geo.size.height)
            }
            .scrollBounceBehavior(.basedOnSize)
            }
        }
        .task {
            try? await Task.sleep(for: .milliseconds(150))
            withAnimation(.spring(response: 0.35, dampingFraction: 0.5)) { stamp = true }
        }
    }
}

// A banner that drops in mid-run, like "You passed Tiko!".
struct RunToast: View {
    let text: String
    var mood: TikoMood = .sad

    var body: some View {
        HStack(spacing: 8) {
            TikoView(mood: mood, size: 34, still: true, interactive: false)
            Text(text).font(.display(15, .heavy)).foregroundStyle(Theme.ink)
        }
        .padding(.leading, 6).padding(.trailing, 14).padding(.vertical, 5)
        .clay(Theme.lime, radius: 20, depth: 4)
        .allowsHitTesting(false)
    }
}

// The run clock, red and pulsing in the last 10 seconds.
struct RunClock: View {
    let seconds: Double
    let live: Bool

    var body: some View {
        let s = Int(seconds.rounded(.up))
        Text(String(format: "%d:%02d", s / 60, s % 60))
            .font(.mono(16, .heavy))
            .foregroundStyle(seconds <= 10 && live ? Theme.red : Theme.lime)
            .scaleEffect(seconds <= 10 && live && Int(seconds * 2) % 2 == 0 ? 1.12 : 1)
            .animation(.easeOut(duration: 0.2), value: Int(seconds * 2))
    }
}

// How long a run lasts. Debug builds take `-RunSeconds n` so tests can
// reach the end screen quickly.
enum RunLength {
    static func seconds(_ normal: Double) -> Double {
        #if DEBUG
        let args = ProcessInfo.processInfo.arguments
        if let i = args.firstIndex(of: "-RunSeconds"), i + 1 < args.count, let v = Double(args[i + 1]) { return v }
        #endif
        return normal
    }
}
