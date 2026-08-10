import { inject, Injectable } from '@angular/core';
import { TranslateService } from '@ngx-translate/core';

export const LANG_STORAGE_KEY = 'nextapply_lang';
const SUPPORTED_LANGS = ['fr', 'en'] as const;
type SupportedLang = (typeof SUPPORTED_LANGS)[number];

@Injectable({ providedIn: 'root' })
export class LanguageService {
  private readonly translate = inject(TranslateService);

  readonly supportedLangs = SUPPORTED_LANGS;

  init(): void {
    const saved = localStorage.getItem(LANG_STORAGE_KEY) as SupportedLang | null;
    const lang = saved && this.isSupported(saved) ? saved : 'fr';
    this.translate.setDefaultLang('fr');
    this.translate.use(lang);
  }

  currentLang(): SupportedLang {
    return (this.translate.currentLang as SupportedLang) ?? 'fr';
  }

  setLang(lang: SupportedLang): void {
    this.translate.use(lang);
    localStorage.setItem(LANG_STORAGE_KEY, lang);
  }

  private isSupported(lang: string): lang is SupportedLang {
    return (SUPPORTED_LANGS as readonly string[]).includes(lang);
  }
}
