// Τα σχήματα των δεδομένων, ίδια με τα DTOs του Spring Boot backend.
// Τα ids είναι κείμενο 12 χαρακτήρων: αρχικά πίνακα + 10 ψηφία (π.χ. TM4829301746).

export type Role = 'ADMIN' | 'USER';

export interface User {
  id: string;
  fullName: string;
  email: string;
  role: Role;
  createdAt: string;
  /** null = χωρίς φωτογραφία. Θέλει token, γι' αυτό το φορτώνει το <app-avatar>. */
  avatarUrl: string | null;
}

export interface AuthResponse {
  token: string;
  user: User;
}

export interface Announcement {
  id: string;
  title: string;
  body: string;
  imageUrl: string | null;
  pinned: boolean;
  authorName: string;
  createdAt: string;
}

export interface AnnouncementRequest {
  title: string;
  body: string;
  imageUrl: string | null;
  pinned: boolean;
}

export interface Team {
  id: string;
  name: string;
  logoUrl: string | null;
  ourTeam: boolean;
}

export interface TeamRequest {
  name: string;
  logoUrl: string | null;
  ourTeam: boolean;
}

export type MatchStatus = 'SCHEDULED' | 'FINISHED' | 'POSTPONED';
export type Outcome = 'WIN' | 'DRAW' | 'LOSS';

export interface Match {
  id: string;
  homeTeam: Team;
  awayTeam: Team;
  kickoff: string; // "2026-12-14T15:00:00"
  venue: string | null;
  round: number | null;
  homeScore: number | null;
  awayScore: number | null;
  status: MatchStatus;
  outcome: Outcome | null;
}

/** Μία αγωνιστική με τους αγώνες της (finished = πόσοι έχουν σκορ). */
/** Μία αγωνιστική χωρίς τους αγώνες της. */
export interface RoundSummary {
  round: number;
  finished: number;
  total: number;
}

export interface Round {
  round: number;
  finished: number;
  total: number;
  matches: Match[];
}

export type MatchEventType = 'GOAL' | 'PENALTY_GOAL' | 'OWN_GOAL' | 'YELLOW_CARD' | 'RED_CARD' | 'SUBSTITUTION';

export const EVENT_TYPES: { value: MatchEventType; label: string }[] = [
  { value: 'GOAL', label: 'Γκολ' },
  { value: 'PENALTY_GOAL', label: 'Γκολ με πέναλτι' },
  { value: 'OWN_GOAL', label: 'Αυτογκόλ' },
  { value: 'YELLOW_CARD', label: 'Κίτρινη κάρτα' },
  { value: 'RED_CARD', label: 'Κόκκινη κάρτα' },
  { value: 'SUBSTITUTION', label: 'Αλλαγή' },
];

export const GOAL_TYPES: MatchEventType[] = ['GOAL', 'PENALTY_GOAL', 'OWN_GOAL'];

/** player = σκόρερ / κάρτα / μπαίνει· otherPlayer = ασίστ / βγαίνει. */
export interface MatchEvent {
  id: string;
  type: MatchEventType;
  typeLabel: string;
  minute: number;
  teamId: string; // για αυτογκόλ: η ομάδα που παίρνει το γκολ
  homeTeam: boolean;
  playerId: string | null;
  playerName: string | null;
  otherPlayerId: string | null;
  otherPlayerName: string | null;
}

export interface EventRequest {
  type: MatchEventType;
  minute: number;
  teamId: string;
  playerId: string | null;
  playerName: string | null;
  otherPlayerId: string | null;
  otherPlayerName: string | null;
}

export interface LineupPlayer {
  playerId: string;
  fullName: string;
  /** Το νούμερο σε αυτόν τον αγώνα (1–20). */
  number: number | null;
  /** Το νούμερο στο ρόστερ. */
  shirtNumber: number | null;
  position: Position;
  positionLabel: string;
}

export interface MatchDetails {
  match: Match;
  events: MatchEvent[];
  starters: LineupPlayer[];
  bench: LineupPlayer[];
}

export interface MatchRequest {
  homeTeamId: string;
  awayTeamId: string;
  kickoff: string;
  venue: string | null;
  round: number;
}

export interface StandingRow {
  position: number;
  teamId: string;
  teamName: string;
  ourTeam: boolean;
  played: number;
  wins: number;
  draws: number;
  losses: number;
  goalsFor: number;
  goalsAgainst: number;
  points: number;
  goalDifference: number;
}

export type Position = 'GOALKEEPER' | 'DEFENDER' | 'MIDFIELDER' | 'FORWARD';

export const POSITIONS: { value: Position; label: string; group: string }[] = [
  { value: 'GOALKEEPER', label: 'Τερματοφύλακας', group: 'Τερματοφύλακες' },
  { value: 'DEFENDER', label: 'Αμυντικός', group: 'Αμυντικοί' },
  { value: 'MIDFIELDER', label: 'Μέσος', group: 'Μέσοι' },
  { value: 'FORWARD', label: 'Επιθετικός', group: 'Επιθετικοί' },
];

export interface Player {
  id: string;
  firstName: string;
  lastName: string;
  fullName: string;
  shirtNumber: number | null;
  position: Position;
  positionLabel: string;
  photoUrl: string | null;
  active: boolean;
  birthDate: string | null; // "2000-05-01"
  age: number | null;
  bio: string | null;
}

export interface PlayerRequest {
  firstName: string;
  lastName: string;
  shirtNumber: number | null;
  position: Position;
  photoUrl: string | null;
  active: boolean;
  birthDate: string | null;
  bio: string | null;
}

// ---------- Στατιστικά παικτών (υπολογίζονται από συνθέσεις και γεγονότα) ----------

export interface PlayerStats {
  playerId: string;
  fullName: string;
  shirtNumber: number | null;
  position: Position;
  positionLabel: string;
  photoUrl: string | null;
  appearances: number;
  starts: number;
  minutes: number;
  goals: number;
  assists: number;
  yellowCards: number;
  redCards: number;
}

/** Γκολ της ομάδας: σύνολα από τα σκορ, ημίχρονα από τα γεγονότα (Α' = έως και 45'). */
export interface TeamGoalStats {
  matches: number;
  minutesPlayed: number;
  goalsFor: number;
  goalsAgainst: number;
  /** Κάθε πόσα λεπτά σκοράρουμε· null χωρίς γκολ. */
  minutesPerGoal: number | null;
  minutesPerGoalConceded: number | null;
  goalsForFirstHalf: number;
  goalsForSecondHalf: number;
  goalsAgainstFirstHalf: number;
  goalsAgainstSecondHalf: number;
}

export interface StatsOverview {
  team: TeamGoalStats;
  /** Οι πρώτοι 5 σε κάθε κατηγορία (μόνο όσοι έχουν τιμή > 0). */
  leaders: { minutes: PlayerStats[]; goals: PlayerStats[]; cards: PlayerStats[] };
}

export interface PlayerMatchLine {
  match: Match;
  started: boolean;
  minutes: number;
  goals: number;
  assists: number;
  yellowCards: number;
  redCards: number;
}

export interface PlayerProfile {
  player: Player;
  totals: PlayerStats;
  matches: PlayerMatchLine[];
}

export interface Home {
  nextMatch: Match | null;
  lastResult: Match | null;
  ourStanding: StandingRow | null;
  latestAnnouncements: Announcement[];
}

// ---------- «Σύλλογος» ----------

export interface AboutFact {
  label: string;
  value: string;
}

export interface HistoryEvent {
  year: string;
  title: string;
  text: string;
}

export interface TeamValue {
  title: string;
  text: string;
}

/** Στοιχεία επικοινωνίας: ό,τι είναι κενό δεν εμφανίζεται. Οι σύνδεσμοι είναι https://. */
export interface TeamContact {
  phone: string;
  email: string;
  street: string;
  postalCode: string;
  city: string;
  facebookUrl: string;
  instagramUrl: string;
}

export interface AboutRequest {
  facts: AboutFact[];
  intro: string[];
  history: HistoryEvent[];
  values: TeamValue[];
  contact: TeamContact;
}

/** updatedAt: null όσο ο admin δεν έχει αλλάξει τα αρχικά κείμενα. */
export interface About extends AboutRequest {
  updatedAt: string | null;
}

// ---------- Τεχνικό επιτελείο ----------

export type StaffRole = 'HEAD_COACH' | 'FITNESS_COACH' | 'DOCTOR';

/** Με τη σειρά που εμφανίζονται στη σελίδα «Ρόστερ». */
export const STAFF_ROLES: { value: StaffRole; label: string }[] = [
  { value: 'HEAD_COACH', label: 'Προπονητής' },
  { value: 'FITNESS_COACH', label: 'Γυμναστής' },
  { value: 'DOCTOR', label: 'Ιατρός' },
];

export interface StaffMember {
  id: string;
  firstName: string;
  lastName: string;
  fullName: string;
  role: StaffRole;
  roleLabel: string;
  photoUrl: string | null;
  active: boolean;
}

export interface StaffRequest {
  firstName: string;
  lastName: string;
  role: StaffRole;
  photoUrl: string | null;
  active: boolean;
}

// ---------- Συνδρομή ----------
// Ποσά σε λεπτά του ευρώ (1000 = 10,00 €). Ημερομηνίες συνδρομής ως «YYYY-MM-DD».

export type PaymentMethod = 'VIVA' | 'MANUAL';

export interface SubscriptionPayment {
  id: string;
  userId: string;
  userName: string;
  userEmail: string;
  amountCents: number;
  months: number;
  method: PaymentMethod;
  periodStart: string;
  periodEnd: string;
  paidAt: string;
  note: string | null;
}

export interface MySubscription {
  monthlyAmountCents: number;
  /** Η τελευταία μέρα που καλύπτεται· null = δεν έχει πληρώσει ποτέ. */
  paidUntil: string | null;
  active: boolean;
  /** Αν είναι ενεργή η πληρωμή με κάρτα (Viva Wallet). */
  cardPayments: boolean;
  payments: SubscriptionPayment[];
}

export interface MemberSubscription {
  userId: string;
  fullName: string;
  email: string;
  paidUntil: string | null;
  active: boolean;
}

export interface SubscriptionOverview {
  monthlyAmountCents: number;
  cardPayments: boolean;
  members: MemberSubscription[];
  payments: SubscriptionPayment[];
}
