import AppCore
import Domain
import Foundation
import Networking
import Tiko

public enum HomeAction: Sendable {
    case challenge, daily
}

@MainActor
@Observable
public final class HomeViewModel {
    public private(set) var me: Me?
    public private(set) var duels: [DuelSummary] = []
    public private(set) var board: Board?
    // Your rating in each subject, for the Coding card. Optional: Home
    // works without it.
    public private(set) var subjects: SubjectRatings?
    // Today's sheet (0032): nil on an older server (one Aptitude Daily).
    public private(set) var today: DailyToday?
    public private(set) var openingDaily: Subject?
    public private(set) var error: String?
    public private(set) var busy: HomeAction?

    // The placement test you're preparing for.
    public let drive: DriveViewModel
    // Every day you finished the Daily Challenge.
    public let calendar: DailyCalendarViewModel
    // Today's Daily Challenge was done since the last load: home stays on
    // its page to show the day filling in, rather than moving on.
    public private(set) var dailyJustDone = false

    private let api: any APIClient
    let router: AppRouter
    // The Streak Tower moment, checked every time Home loads.
    public var streak: StreakState?
    // Tiko's note on the streak chip ("Day 5 done!"), when it's due.
    public var streakNote: Int?

    public init(api: any APIClient, router: AppRouter) {
        self.api = api
        self.router = router
        drive = DriveViewModel(api: api, router: router)
        calendar = DailyCalendarViewModel(api: api)
    }

    // The test loads alongside the rest, so home first shows up with the
    // Today deck already on the right page.
    public func load() async {
        async let test: Void = drive.load()
        async let m = api.me()
        async let d = api.myDuels(limit: 8)
        async let b = api.leaderboard(.college, limit: 5)
        async let s = try? api.mySubjects()
        async let t = try? api.dailyToday()
        await test
        if let ratings = await s { subjects = ratings }
        if let sheet = await t { today = sheet }
        do {
            let (me, duels, board) = try await (m, d, b)
            dailyJustDone = self.me.map { $0.quests.daily == 0 && me.quests.daily > 0 } ?? false
            self.me = me
            streak?.check(me)
            // The full moment already says it; otherwise a small note.
            if let streak, streak.pending == nil, streak.noteDue(me) { streakNote = me.streak }
            self.duels = duels
            self.board = board
            error = nil
        } catch {
            // Cancelled part-way (a pull-to-refresh restarted): keep what's shown.
            if !error.isCancellation { self.error = error.localizedDescription }
        }
    }

    // The Today page worth opening on: a Daily Challenge just done, the
    // placement test on its day or after it, then an unplayed Daily
    // Challenge, then unfinished goals, then the countdown.
    public var suggestedPage: TodayPage {
        guard let me else { return .daily }
        if dailyJustDone { return .daily }
        if drive.stage == .today || drive.stage == .howDidItGo { return .test }
        if me.quests.daily == 0 { return .daily }
        if me.goalsDone < me.goals.count { return .goals }
        if case .upcoming = drive.stage { return .test }
        return .daily
    }

    // A live room, and its lobby to share the link from. Guests sign in
    // there first, since friend duels are between saved accounts.
    public func startChallenge() {
        router.open(.newRoom)
    }

    public func startDaily() async {
        guard busy == nil else { return }
        busy = .daily
        error = nil
        do {
            // With today's sheet, "the Daily" is your Daily (the subject you play most).
            let ref = if let today { try await api.dailyChallenge(today.main) } else { try await api.dailyChallenge() }
            router.open(.duel(ref.duelId))
        } catch {
            self.error = error.localizedDescription
        }
        busy = nil
    }

    // A row of today's sheet: your result if you've played it, else the run.
    public func openDaily(_ row: DailyRow) async {
        if row.done, let id = row.duelId { return router.open(.result(id)) }
        guard openingDaily == nil else { return }
        openingDaily = row.subject
        defer { openingDaily = nil }
        do {
            router.open(.duel(try await api.dailyChallenge(row.subject).duelId))
        } catch {
            self.error = error.localizedDescription
        }
    }

    public func openPuzzle() {
        guard let today else { return }
        router.open(.dailyPuzzle(MiniGame(today.puzzle.game)))
    }

    // Your newest challenge link, while it can still be accepted (7 days).
    func latestChallenge(now: Date) -> DuelSummary? {
        duels.first { d in
            guard d.code != nil, let created = d.created else { return false }
            return now.timeIntervalSince(created) < 7 * 86_400
        }
    }

    // What Tiko says on the home tab: the most useful nudge first.
    var nudge: CompanionPage {
        guard let me else { return CompanionPage() }
        if me.gamesPlayed == 0 { return CompanionPage(mood: .wave, say: "Start your first duel and I'll cheer you on!") }
        if me.streak > 0 && !me.playedToday {
            return CompanionPage(mood: .think, say: "Your \(me.streak)-day streak needs a duel today!")
        }
        if me.quests.daily == 0 { return CompanionPage(mood: .point, say: "Today's Daily Challenge is waiting for you.") }
        if me.quests.quickWins >= 2 && me.quests.accepted >= 1 {
            return CompanionPage(mood: .cheer, say: "Every goal done today. You're on fire!")
        }
        return CompanionPage(mood: .happy)
    }
}
