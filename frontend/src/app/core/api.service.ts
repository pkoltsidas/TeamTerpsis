import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { API_BASE } from './config';
import {
  About,
  AboutRequest,
  AcademyCoachAdmin,
  AcademyCoachRequest,
  AcademyGroupAdmin,
  AcademyGroupRequest,
  AcademyMatch,
  AcademyMatchRequest,
  AcademySettings,
  Announcement,
  AnnouncementRequest,
  EventRequest,
  Match,
  MatchDetails,
  MatchRequest,
  MatchStatus,
  MyRewards,
  MySubscription,
  PaymentAuditEntry,
  Player,
  PlayerRequest,
  StaffMember,
  StaffRequest,
  RewardRequest,
  RewardRules,
  RewardsOverview,
  SubscriptionOverview,
  Team,
  TeamRequest,
} from './models';

/**
 * Οι κλήσεις που ΑΛΛΑΖΟΥΝ δεδομένα (admin).
 * Οι αναγνώσεις γίνονται με httpResource μέσα στις σελίδες, στις διευθύνσεις του URLS.
 */
export const URLS = {
  home: `${API_BASE}/home`,
  announcements: `${API_BASE}/announcements`,
  academyNews: `${API_BASE}/announcements?section=ACADEMY`,
  academy: `${API_BASE}/academy`,
  academyMatches: (groupId: string | null) => `${API_BASE}/academy/matches${groupId ? `?group=${encodeURIComponent(groupId)}` : ''}`,
  adminAcademyGroups: `${API_BASE}/admin/academy/groups`,
  adminAcademyCoaches: `${API_BASE}/admin/academy/coaches`,
  adminAcademyMatches: `${API_BASE}/admin/academy/matches`,
  adminAcademySettings: `${API_BASE}/admin/academy/settings`,
  matches: (view: 'upcoming' | 'results' | 'league-upcoming' | 'league-results' | 'all') => `${API_BASE}/matches?view=${view}`,
  match: (id: string) => `${API_BASE}/matches/${id}`,
  standings: `${API_BASE}/standings`,
  players: `${API_BASE}/players`,
  playerStats: `${API_BASE}/players/stats`,
  statsOverview: `${API_BASE}/players/stats/overview`,
  player: (id: string) => `${API_BASE}/players/${id}`,
  teams: `${API_BASE}/teams`,
  about: `${API_BASE}/about`,
  sponsors: `${API_BASE}/sponsors`,
  adminPlayers: `${API_BASE}/admin/players`,
  adminRounds: `${API_BASE}/admin/rounds`,
  adminRoundSummary: `${API_BASE}/admin/rounds/summary`,
  adminRound: (round: number) => `${API_BASE}/admin/rounds/${round}`,
  staff: `${API_BASE}/staff`,
  adminStaff: `${API_BASE}/admin/staff`,
  adminUsers: `${API_BASE}/admin/users`,
  mySubscription: `${API_BASE}/me/subscription`,
  adminSubscriptions: `${API_BASE}/admin/subscriptions`,
  myRewards: `${API_BASE}/me/rewards`,
  myRewardsSummary: `${API_BASE}/me/rewards/summary`,
  adminRewards: `${API_BASE}/admin/rewards`,
  adminRewardsPendingCount: `${API_BASE}/admin/rewards/pending-count`,
};

/** Η συνδρομή μου: η πληρωμή γίνεται στη σελίδα της Viva Wallet, όχι μέσα στο app. */
@Injectable({ providedIn: 'root' })
export class SubscriptionApi {
  private readonly http = inject(HttpClient);

  /** Επιστρέφει τη σελίδα πληρωμής της Viva, όπου πηγαίνει μετά ο browser. */
  checkout(): Observable<{ checkoutUrl: string }> {
    return this.http.post<{ checkoutUrl: string }>(`${URLS.mySubscription}/checkout`, {});
  }

  /** Μετά την επιστροφή από τη Viva: transactionId = το ?t= του URL. */
  confirm(transactionId: string): Observable<MySubscription> {
    return this.http.post<MySubscription>(`${URLS.mySubscription}/confirm`, { transactionId });
  }
}

/** Οι επιβραβεύσεις μου: αγαπημένος παίκτης και εξαργυρώσεις. Όλα επιστρέφουν το ενημερωμένο πορτοφόλι. */
@Injectable({ providedIn: 'root' })
export class RewardsApi {
  private readonly http = inject(HttpClient);

  /** playerId null = χωρίς αγαπημένο. */
  setFavorite(playerId: string | null): Observable<MyRewards> {
    return this.http.put<MyRewards>(`${URLS.myRewards}/favorite`, { playerId });
  }
  redeem(rewardId: string): Observable<MyRewards> {
    return this.http.post<MyRewards>(`${URLS.myRewards}/redeem`, { rewardId });
  }
  cancel(redemptionId: string): Observable<MyRewards> {
    return this.http.post<MyRewards>(`${URLS.myRewards}/redemptions/${redemptionId}/cancel`, {});
  }
}

@Injectable({ providedIn: 'root' })
export class AdminApi {
  private readonly http = inject(HttpClient);
  private readonly base = `${API_BASE}/admin`;

  // Ανακοινώσεις
  createAnnouncement(body: AnnouncementRequest): Observable<Announcement> {
    return this.http.post<Announcement>(`${this.base}/announcements`, body);
  }
  updateAnnouncement(id: string, body: AnnouncementRequest): Observable<Announcement> {
    return this.http.put<Announcement>(`${this.base}/announcements/${id}`, body);
  }
  deleteAnnouncement(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/announcements/${id}`);
  }

  // Ομάδες
  createTeam(body: TeamRequest): Observable<Team> {
    return this.http.post<Team>(`${this.base}/teams`, body);
  }
  updateTeam(id: string, body: TeamRequest): Observable<Team> {
    return this.http.put<Team>(`${this.base}/teams/${id}`, body);
  }
  deleteTeam(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/teams/${id}`);
  }

  // Αγώνες
  createMatch(body: MatchRequest): Observable<Match> {
    return this.http.post<Match>(`${this.base}/matches`, body);
  }
  updateMatch(id: string, body: MatchRequest): Observable<Match> {
    return this.http.put<Match>(`${this.base}/matches/${id}`, body);
  }
  recordResult(id: string, homeScore: number, awayScore: number): Observable<Match> {
    return this.http.put<Match>(`${this.base}/matches/${id}/result`, { homeScore, awayScore });
  }
  changeStatus(id: string, status: Exclude<MatchStatus, 'FINISHED'>): Observable<Match> {
    return this.http.put<Match>(`${this.base}/matches/${id}/status`, { status });
  }
  deleteMatch(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/matches/${id}`);
  }

  // Λεπτομέρειες αγώνα
  addEvent(matchId: string, body: EventRequest): Observable<MatchDetails> {
    return this.http.post<MatchDetails>(`${this.base}/matches/${matchId}/events`, body);
  }
  updateEvent(matchId: string, eventId: string, body: EventRequest): Observable<MatchDetails> {
    return this.http.put<MatchDetails>(`${this.base}/matches/${matchId}/events/${eventId}`, body);
  }
  deleteEvent(matchId: string, eventId: string): Observable<MatchDetails> {
    return this.http.delete<MatchDetails>(`${this.base}/matches/${matchId}/events/${eventId}`);
  }
  saveLineup(
    matchId: string,
    starters: { playerId: string; number: number }[],
    bench: { playerId: string; number: number }[],
  ): Observable<MatchDetails> {
    return this.http.put<MatchDetails>(`${this.base}/matches/${matchId}/lineup`, { starters, bench });
  }

  // Ρόστερ
  createPlayer(body: PlayerRequest): Observable<Player> {
    return this.http.post<Player>(`${this.base}/players`, body);
  }
  updatePlayer(id: string, body: PlayerRequest): Observable<Player> {
    return this.http.put<Player>(`${this.base}/players/${id}`, body);
  }
  deletePlayer(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/players/${id}`);
  }

  // «Σύλλογος»
  updateAbout(body: AboutRequest): Observable<About> {
    return this.http.put<About>(`${this.base}/about`, body);
  }

  // Τεχνικό επιτελείο
  createStaff(body: StaffRequest): Observable<StaffMember> {
    return this.http.post<StaffMember>(`${this.base}/staff`, body);
  }
  updateStaff(id: string, body: StaffRequest): Observable<StaffMember> {
    return this.http.put<StaffMember>(`${this.base}/staff/${id}`, body);
  }
  deleteStaff(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/staff/${id}`);
  }

  // Ακαδημία
  createAcademyGroup(body: AcademyGroupRequest): Observable<AcademyGroupAdmin> {
    return this.http.post<AcademyGroupAdmin>(`${this.base}/academy/groups`, body);
  }
  updateAcademyGroup(id: string, body: AcademyGroupRequest): Observable<AcademyGroupAdmin> {
    return this.http.put<AcademyGroupAdmin>(`${this.base}/academy/groups/${id}`, body);
  }
  /** Η νέα σειρά των τμημάτων (όλα τα ids). */
  reorderAcademyGroups(ids: string[]): Observable<AcademyGroupAdmin[]> {
    return this.http.put<AcademyGroupAdmin[]>(`${this.base}/academy/groups/order`, { ids });
  }
  deleteAcademyGroup(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/academy/groups/${id}`);
  }
  createAcademyCoach(body: AcademyCoachRequest): Observable<AcademyCoachAdmin> {
    return this.http.post<AcademyCoachAdmin>(`${this.base}/academy/coaches`, body);
  }
  updateAcademyCoach(id: string, body: AcademyCoachRequest): Observable<AcademyCoachAdmin> {
    return this.http.put<AcademyCoachAdmin>(`${this.base}/academy/coaches/${id}`, body);
  }
  deleteAcademyCoach(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/academy/coaches/${id}`);
  }
  createAcademyMatch(body: AcademyMatchRequest): Observable<AcademyMatch> {
    return this.http.post<AcademyMatch>(`${this.base}/academy/matches`, body);
  }
  updateAcademyMatch(id: string, body: AcademyMatchRequest): Observable<AcademyMatch> {
    return this.http.put<AcademyMatch>(`${this.base}/academy/matches/${id}`, body);
  }
  deleteAcademyMatch(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/academy/matches/${id}`);
  }
  updateAcademySettings(body: AcademySettings): Observable<AcademySettings> {
    return this.http.put<AcademySettings>(`${this.base}/academy/settings`, body);
  }

  // Χρήστες
  deleteUser(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/users/${id}`);
  }

  // Συνδρομές
  setSubscriptionAmount(monthlyAmountCents: number): Observable<SubscriptionOverview> {
    return this.http.put<SubscriptionOverview>(`${this.base}/subscriptions/settings`, { monthlyAmountCents });
  }
  addManualPayment(userId: string, months: number, note: string, memberCode: string): Observable<SubscriptionOverview> {
    return this.http.post<SubscriptionOverview>(`${this.base}/subscriptions/${userId}/manual`, { months, note, memberCode });
  }
  /** Ακύρωση πληρωμής (επιστροφή χρημάτων): τα χρήματα επιστρέφονται χωριστά, από τη Viva. */
  refundPayment(paymentId: string): Observable<SubscriptionOverview> {
    return this.http.post<SubscriptionOverview>(`${this.base}/subscriptions/payments/${paymentId}/refund`, {});
  }
  /** Το ιστορικό (audit) μιας πληρωμής, με χρονική σειρά. */
  paymentAudit(paymentId: string): Observable<PaymentAuditEntry[]> {
    return this.http.get<PaymentAuditEntry[]>(`${this.base}/subscriptions/payments/${paymentId}/audit`);
  }

  // Επιβραβεύσεις
  setRewardRules(rules: RewardRules): Observable<RewardsOverview> {
    return this.http.put<RewardsOverview>(`${this.base}/rewards/rules`, rules);
  }
  createReward(body: RewardRequest): Observable<RewardsOverview> {
    return this.http.post<RewardsOverview>(`${this.base}/rewards/catalog`, body);
  }
  updateReward(id: string, body: RewardRequest): Observable<RewardsOverview> {
    return this.http.put<RewardsOverview>(`${this.base}/rewards/catalog/${id}`, body);
  }
  deleteReward(id: string): Observable<RewardsOverview> {
    return this.http.delete<RewardsOverview>(`${this.base}/rewards/catalog/${id}`);
  }
  /** Το δώρο παραδόθηκε: αφαιρούνται οι πόντοι από το πορτοφόλι του μέλους. */
  completeRedemption(id: string, note: string, memberCode: string): Observable<RewardsOverview> {
    return this.http.post<RewardsOverview>(`${this.base}/rewards/redemptions/${id}/complete`, { note, memberCode });
  }
  rejectRedemption(id: string, note: string): Observable<RewardsOverview> {
    return this.http.post<RewardsOverview>(`${this.base}/rewards/redemptions/${id}/reject`, { note });
  }
  adjustPoints(userId: string, points: number, note: string): Observable<RewardsOverview> {
    return this.http.post<RewardsOverview>(`${this.base}/rewards/members/${userId}/adjust`, { points, note });
  }
}
