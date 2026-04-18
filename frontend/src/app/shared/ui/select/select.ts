import { Component, Input } from '@angular/core';

@Component({
  selector: 'app-select',
  templateUrl: './select.html',
  styleUrl: './select.css',
})
export class Select {
  @Input() label = '';
  @Input() hint = '';
  @Input() error = '';
}
