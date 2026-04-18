import { Component, Input } from '@angular/core';

import {
  ApplicationStatus,
  getApplicationStatusLabel,
} from '../../../../core/models/application.models';

@Component({
  selector: 'app-application-status-badge',
  template: '{{ label }}',
  styleUrl: './application-status-badge.css',
  host: {
    '[attr.data-status]': 'status',
  },
})
export class ApplicationStatusBadge {
  @Input({ required: true }) status!: ApplicationStatus;

  get label(): string {
    return getApplicationStatusLabel(this.status);
  }
}
