import { Component, ElementRef, HostListener, inject, signal } from '@angular/core';
import { TranslatePipe } from '@ngx-translate/core';

import { LanguageService } from '../../../core/services/language.service';

@Component({
  selector: 'app-lang-switcher',
  imports: [TranslatePipe],
  templateUrl: './lang-switcher.html',
  styleUrl: './lang-switcher.css',
})
export class LangSwitcher {
  private readonly languageService = inject(LanguageService);
  private readonly elementRef = inject(ElementRef);

  readonly open = signal(false);
  readonly langs = this.languageService.supportedLangs;

  @HostListener('document:click', ['$event'])
  onDocumentClick(event: MouseEvent): void {
    if (!this.elementRef.nativeElement.contains(event.target)) {
      this.open.set(false);
    }
  }

  currentLang(): string {
    return this.languageService.currentLang();
  }

  selectLang(lang: 'fr' | 'en'): void {
    this.languageService.setLang(lang);
    this.open.set(false);
  }

  toggle(): void {
    this.open.update((v) => !v);
  }
}
