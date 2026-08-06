import { Injectable, signal } from '@angular/core';

const STORAGE_KEY = 'nextapply_theme';
export type Theme = 'light' | 'dark';

@Injectable({ providedIn: 'root' })
export class ThemeService {
  readonly current = signal<Theme>('light');

  init(): void {
    const saved = localStorage.getItem(STORAGE_KEY) as Theme | null;
    const theme = saved === 'dark' ? 'dark' : 'light';
    this.apply(theme);
  }

  toggle(): void {
    this.apply(this.current() === 'light' ? 'dark' : 'light');
  }

  setTheme(theme: Theme): void {
    this.apply(theme);
  }

  private apply(theme: Theme): void {
    this.current.set(theme);
    document.documentElement.setAttribute('data-theme', theme);
    localStorage.setItem(STORAGE_KEY, theme);
  }
}
