import { Component, Input } from '@angular/core';

type CardTone = 'default' | 'muted' | 'interactive';

@Component({
  selector: 'app-card',
  template: '<ng-content />',
  styleUrl: './card.css',
  host: {
    '[class]': '"ui-card ui-card--" + tone',
  },
})
export class Card {
  @Input() tone: CardTone = 'default';
}
