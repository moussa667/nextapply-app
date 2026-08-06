import { Injectable, signal } from '@angular/core';

const PROFILE_PHOTOS_KEY = 'nextapply.profilePhotos';

@Injectable({ providedIn: 'root' })
export class ProfilePhotoService {
  readonly photos = signal<Record<string, string>>(this.readStorage());

  getPhoto(userId: string): string | null {
    return this.photos()[userId] ?? null;
  }

  savePhoto(userId: string, dataUrl: string): void {
    const nextPhotos = {
      ...this.photos(),
      [userId]: dataUrl,
    };

    this.photos.set(nextPhotos);
    this.writeStorage(nextPhotos);
  }

  removePhoto(userId: string): void {
    const nextPhotos = { ...this.photos() };
    delete nextPhotos[userId];

    this.photos.set(nextPhotos);
    this.writeStorage(nextPhotos);
  }

  private readStorage(): Record<string, string> {
    try {
      const value = localStorage.getItem(PROFILE_PHOTOS_KEY);

      if (!value) {
        return {};
      }

      const parsed = JSON.parse(value);
      return typeof parsed === 'object' && parsed !== null ? (parsed as Record<string, string>) : {};
    } catch {
      return {};
    }
  }

  private writeStorage(value: Record<string, string>): void {
    try {
      localStorage.setItem(PROFILE_PHOTOS_KEY, JSON.stringify(value));
    } catch {
      // Storage can be unavailable or full.
    }
  }
}
