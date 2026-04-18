import { Component, Input } from '@angular/core';

type BadgeTone = 'neutral' | 'info' | 'success' | 'warning' | 'danger' | 'primary';

@Component({
  selector: 'app-badge',
  template: '<ng-content />',
  styleUrl: './badge.css',
  host: {
    '[class]': '"ui-badge ui-badge--" + tone',
  },
})
export class Badge {
  @Input() tone: BadgeTone = 'neutral';
}
