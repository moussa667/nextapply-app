import { Component, Input } from '@angular/core';

@Component({
  selector: 'app-section',
  templateUrl: './section.html',
  styleUrl: './section.css',
})
export class Section {
  @Input() eyebrow = '';
  @Input() title = '';
  @Input() description = '';
}
