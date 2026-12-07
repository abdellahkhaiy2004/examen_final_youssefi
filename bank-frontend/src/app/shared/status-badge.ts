import { Component, computed, input } from '@angular/core';

import { TransferStatus } from '../models/transfer.model';

const STATUS_STYLES: Record<TransferStatus, { css: string; icon: string }> = {
  PENDING: { css: 'text-bg-warning', icon: 'bi-hourglass-split' },
  EXECUTED: { css: 'text-bg-success', icon: 'bi-check-circle' },
  REJECTED: { css: 'text-bg-danger', icon: 'bi-x-octagon' },
  CANCELED: { css: 'text-bg-secondary', icon: 'bi-slash-circle' },
};

/** Colored badge for a transfer status. */
@Component({
  selector: 'app-status-badge',
  template: `<span class="badge rounded-pill {{ style().css }}"
    ><i class="bi {{ style().icon }} me-1"></i>{{ status() }}</span
  >`,
})
export class StatusBadge {
  readonly status = input.required<TransferStatus>();
  protected readonly style = computed(() => STATUS_STYLES[this.status()]);
}
