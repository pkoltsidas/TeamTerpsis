import { httpResource } from '@angular/common/http';
import { Component, computed } from '@angular/core';
import { RouterLink } from '@angular/router';
import { URLS } from '../core/api.service';
import { TEAM_LOGO, TEAM_NAME, TEAM_SLOGAN } from '../core/config';
import { About, Sponsor, TeamContact } from '../core/models';

/**
 * Το κάτω μέρος κάθε σελίδας του χρήστη: οι χορηγοί (αν υπάρχουν) και ένα σκούρο footer με το σήμα,
 * την επικοινωνία και τα social. Η επικοινωνία έρχεται από τη σελίδα «Σύλλογος» (ό,τι γράψει ο admin).
 * Αν κάτι δεν φορτώσει, απλώς δεν εμφανίζεται: το footer δεν βγάζει ποτέ μήνυμα σφάλματος.
 */
@Component({
  selector: 'app-site-footer',
  imports: [RouterLink],
  template: `
    <footer>
      @if (sponsors().length) {
        <section class="sponsors" aria-labelledby="h-sponsors">
          <h2 id="h-sponsors">Οι χορηγοί μας</h2>
          <p class="thanks">Ευχαριστούμε όσους στηρίζουν την ομάδα.</p>
          <ul class="sponsor-grid" [style.--per-row]="perRow()">
            @for (s of sponsors(); track s.logoUrl) {
              <li>
                @if (s.url) {
                  <a class="sponsor" [href]="s.url" target="_blank" rel="noopener" [attr.aria-label]="s.name + ' (ανοίγει σε νέα καρτέλα)'">
                    <img [src]="s.logoUrl" [alt]="s.name" loading="lazy" decoding="async" />
                  </a>
                } @else {
                  <div class="sponsor"><img [src]="s.logoUrl" [alt]="s.name" loading="lazy" decoding="async" /></div>
                }
              </li>
            }
          </ul>
        </section>
      }

      <div class="dark">
        <div class="cols">
          <div class="brand">
            <img [src]="teamLogo" alt="" width="52" height="52" />
            <div>
              <p class="team">
                <span class="sr-only">{{ teamName }}</span>
                <span class="brand-name" aria-hidden="true">
                  <span class="bn-main">ΑΟ ΤΕΡΨΙΘΕΑ</span>
                  <span class="bn-place">ΓΛΥΦΑΔΑΣ</span>
                </span>
              </p>
              <p class="slogan">{{ teamSlogan }}</p>
            </div>
          </div>

          @if (contact(); as c) {
            @if (c.phone || c.email || address(c)) {
              <div class="col">
                <h2>Επικοινωνία</h2>
                <ul class="contact">
                  @if (c.phone) {
                    <li>
                      <svg aria-hidden="true" viewBox="0 0 24 24"><path d="M22 16.9v3a2 2 0 0 1-2.2 2 19.8 19.8 0 0 1-8.6-3.1 19.5 19.5 0 0 1-6-6A19.8 19.8 0 0 1 2.1 4.2 2 2 0 0 1 4.1 2h3a2 2 0 0 1 2 1.7c.1.9.4 1.8.7 2.7a2 2 0 0 1-.5 2.1L8 9.8a16 16 0 0 0 6 6l1.3-1.3a2 2 0 0 1 2.1-.4c.9.3 1.8.6 2.7.7a2 2 0 0 1 1.7 2z" /></svg>
                      <a [href]="'tel:' + telHref(c.phone)">{{ c.phone }}</a>
                    </li>
                  }
                  @if (c.email) {
                    <li>
                      <svg aria-hidden="true" viewBox="0 0 24 24"><rect x="2" y="4" width="20" height="16" rx="2" /><path d="M22 6l-10 7L2 6" /></svg>
                      <a [href]="'mailto:' + c.email">{{ c.email }}</a>
                    </li>
                  }
                  @if (address(c); as addr) {
                    <li>
                      <svg aria-hidden="true" viewBox="0 0 24 24"><path d="M12 22s7-6.1 7-12a7 7 0 0 0-14 0c0 5.9 7 12 7 12z" /><circle cx="12" cy="10" r="2.5" /></svg>
                      <a [href]="mapUrl(addr)" target="_blank" rel="noopener" [attr.aria-label]="addr + ' (χάρτης, ανοίγει σε νέα καρτέλα)'">{{ addr }}</a>
                    </li>
                  }
                </ul>
              </div>
            }
            @if (c.facebookUrl || c.instagramUrl) {
              <div class="col">
                <h2>Ακολούθησέ μας</h2>
                <div class="social">
                  @if (c.facebookUrl) {
                    <a [href]="c.facebookUrl" target="_blank" rel="noopener" aria-label="Facebook (ανοίγει σε νέα καρτέλα)">
                      <svg aria-hidden="true" viewBox="0 0 24 24"><path d="M15 3h-2.5A4.5 4.5 0 0 0 8 7.5V10H5.5v3.5H8V21h3.5v-7.5H14l.5-3.5h-3V7.8c0-.7.6-1.3 1.3-1.3H15z" /></svg>
                    </a>
                  }
                  @if (c.instagramUrl) {
                    <a [href]="c.instagramUrl" target="_blank" rel="noopener" aria-label="Instagram (ανοίγει σε νέα καρτέλα)">
                      <svg aria-hidden="true" viewBox="0 0 24 24"><rect x="3" y="3" width="18" height="18" rx="5" /><circle cx="12" cy="12" r="4" /><circle cx="17.5" cy="6.5" r="0.6" /></svg>
                    </a>
                  }
                </div>
              </div>
            }
          }
        </div>

        <div class="bottom">
          <span>© {{ year }} {{ teamName }}</span>
          <a routerLink="/about">Ο σύλλογος</a>
        </div>
      </div>
    </footer>
  `,
  styles: `
    :host { display: block; }
    h2 { margin: 0; }
    ul { list-style: none; margin: 0; padding: 0; }

    /* ---------- Χορηγοί ---------- */
    .sponsors {
      background: var(--bg);
      border-top: 1px solid var(--line);
      padding: 32px var(--gutter) 36px;
    }
    .sponsors h2 { text-align: center; color: var(--ink); font-size: 20px; font-weight: 800; }
    .thanks { text-align: center; color: var(--muted); font-size: 14px; margin: 4px 0 20px; }
    /*
     * Πόσοι ανά σειρά: το perRow() (το πολύ 5). Η τελευταία σειρά, αν δεν είναι γεμάτη, στοιχίζεται στο κέντρο.
     * Κάθε κάρτα έχει το πλάτος της σειράς διά perRow, αλλά όχι πάνω από 240px (λίγοι χορηγοί = όχι τεράστιες κάρτες).
     */
    .sponsor-grid { --gap: 12px; display: flex; flex-wrap: wrap; justify-content: center; gap: var(--gap); }
    .sponsor-grid li { flex: 0 0 min(240px, calc((100% - (var(--per-row) - 1) * var(--gap)) / var(--per-row))); min-width: 0; }
    .sponsor {
      display: flex;
      align-items: center;
      justify-content: center;
      height: 104px;
      padding: 12px;
      background: var(--card);
      border: 1px solid var(--line);
      border-radius: 14px;
      transition: transform 0.15s ease, box-shadow 0.15s ease;
    }
    .sponsor img { max-width: 100%; max-height: 100%; object-fit: contain; border-radius: 6px; }
    a.sponsor:hover,
    a.sponsor:focus-visible { transform: translateY(-2px); box-shadow: 0 6px 16px rgba(10, 22, 48, 0.1); }
    @media (prefers-reduced-motion: reduce) {
      .sponsor { transition: none; }
      a.sponsor:hover, a.sponsor:focus-visible { transform: none; }
    }

    /* ---------- Σκούρο footer ---------- */
    .dark {
      background: var(--brand-dark);
      color: var(--on-brand-muted);
      padding: 36px var(--gutter) 24px;
      font-size: 14px;
    }
    .dark a { color: #fff; }
    .cols { display: grid; grid-template-columns: 1.3fr 1fr 1fr; gap: 28px 32px; }
    .brand { display: flex; align-items: center; gap: 14px; }
    .brand img { width: 52px; height: 52px; object-fit: contain; background: #fff; border-radius: 12px; padding: 3px; flex-shrink: 0; }
    .team { color: #fff; margin: 0; }
    /* Το όνομα σε δύο γραμμές, με γαλάζια γραμμή ανάμεσα (όπως στην πάνω μπάρα). */
    .brand-name { display: inline-flex; flex-direction: column; width: max-content; line-height: 1.05; }
    .bn-main { font-size: 17px; font-weight: 900; letter-spacing: 0.05em; padding-bottom: 3px; border-bottom: 2px solid var(--accent); }
    .bn-place { font-size: 11px; font-weight: 600; letter-spacing: 0.3em; color: var(--on-brand-muted); padding-top: 3px; }
    .slogan { margin: 4px 0 0; }
    .col h2 { color: #fff; font-size: 13px; font-weight: 800; letter-spacing: 0.06em; text-transform: uppercase; margin-bottom: 12px; }
    .contact { display: flex; flex-direction: column; gap: 10px; }
    .contact li { display: flex; align-items: flex-start; gap: 10px; min-width: 0; }
    .contact a { overflow-wrap: anywhere; text-decoration: none; }
    .contact a:hover { text-decoration: underline; }
    .contact svg { width: 18px; height: 18px; flex-shrink: 0; margin-top: 1px; fill: none; stroke: var(--accent); stroke-width: 2; stroke-linecap: round; stroke-linejoin: round; }
    .social { display: flex; gap: 10px; }
    .social a {
      width: 44px;
      height: 44px;
      display: flex;
      align-items: center;
      justify-content: center;
      border-radius: 12px;
      background: rgba(255, 255, 255, 0.08);
    }
    .social a:hover { background: rgba(255, 255, 255, 0.16); }
    .social svg { width: 22px; height: 22px; fill: none; stroke: currentColor; stroke-width: 2; stroke-linecap: round; stroke-linejoin: round; }
    .bottom {
      display: flex;
      flex-wrap: wrap;
      justify-content: space-between;
      gap: 8px 16px;
      margin-top: 28px;
      padding-top: 18px;
      border-top: 1px solid rgba(255, 255, 255, 0.12);
      font-size: 13px;
    }

    /* ---------- Tablet: 2 στήλες, το σήμα σε όλη τη σειρά ---------- */
    @media (max-width: 899px) {
      .cols { grid-template-columns: 1fr 1fr; }
      .brand { grid-column: 1 / -1; }
    }

    /* ---------- Ίδιο query με το κάτω μενού (shell.ts): το footer τελειώνει πάνω από το μενού ---------- */
    @media (max-width: 767px), (hover: none) and (pointer: coarse) and (max-height: 500px) {
      /* Στο κινητό πάντα 2 ανά σειρά (ο μονός τελευταίος στο κέντρο) */
      .sponsor-grid { --per-row: 2 !important; --gap: 10px; }
      .sponsor { height: 88px; }
      .dark { padding-bottom: calc(var(--nav-h) + 20px + env(safe-area-inset-bottom)); }
    }

    @media (max-width: 479px) {
      .cols { grid-template-columns: 1fr; }
    }
  `,
})
export class SiteFooter {
  protected readonly teamName = TEAM_NAME;
  protected readonly teamSlogan = TEAM_SLOGAN;
  protected readonly teamLogo = TEAM_LOGO;
  protected readonly year = new Date().getFullYear();

  private readonly sponsorList = httpResource<Sponsor[]>(() => URLS.sponsors);
  private readonly about = httpResource<About>(() => URLS.about);

  /** Σε σφάλμα: κενή λίστα, οπότε η ενότητα δεν εμφανίζεται. */
  protected readonly sponsors = computed(() => (this.sponsorList.hasValue() ? this.sponsorList.value() : []));
  /**
   * Χορηγοί ανά σειρά (το πολύ 5):
   *  - έως 5: όλοι σε μία σειρά
   *  - 6–10: ζυγός → δύο σειρές των μισών (6 → 3+3, 8 → 4+4, 10 → 5+5)·
   *          μονός που διαιρείται με το 3 → τριάδες (9 → 3+3+3)· αλλιώς (7) → 4 και 3 από κάτω, στο κέντρο
   *  - πάνω από 10: πεντάδες, η τελευταία σειρά (ό,τι περισσεύει) στο κέντρο
   */
  protected readonly perRow = computed(() => {
    const n = this.sponsors().length;
    if (n <= 5) return Math.max(n, 1);
    if (n <= 10) {
      if (n % 2 === 0) return n / 2;
      if (n % 3 === 0) return 3;
      return Math.ceil(n / 2);
    }
    return 5;
  });

  /** Σε σφάλμα: null, οπότε οι στήλες επικοινωνίας και social δεν εμφανίζονται. */
  protected readonly contact = computed<TeamContact | null>(() => (this.about.hasValue() ? this.about.value().contact : null));

  /** «Ηλέκτρας 5, 16674 Γλυφάδα» από όσα πεδία υπάρχουν (όπως στη σελίδα «Σύλλογος»). */
  protected address(c: TeamContact): string {
    const town = [c.postalCode, c.city].filter(Boolean).join(' ');
    return [c.street, town].filter(Boolean).join(', ');
  }

  /** Για το tel: κρατάμε μόνο + και ψηφία. */
  protected telHref(phone: string): string {
    return phone.replace(/[^+0-9]/g, '');
  }

  protected mapUrl(address: string): string {
    return 'https://www.google.com/maps/search/?api=1&query=' + encodeURIComponent(address);
  }
}
