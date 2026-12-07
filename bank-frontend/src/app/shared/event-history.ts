import { DatePipe, JsonPipe } from '@angular/common';
import { Component, input, output } from '@angular/core';

import { StoredEvent } from '../models/common.model';

/** Icon shown for an event, chosen from its class name. */
function eventIcon(type: string): string {
  if (type.endsWith('CreatedEvent')) return 'bi-plus-circle text-primary';
  if (type.endsWith('UpdatedEvent')) return 'bi-pencil-square text-info';
  if (type.endsWith('DeletedEvent')) return 'bi-trash text-danger';
  if (type.endsWith('ExecutedEvent')) return 'bi-check-circle text-success';
  if (type.endsWith('RejectedEvent')) return 'bi-x-octagon text-danger';
  if (type.endsWith('CanceledEvent')) return 'bi-slash-circle text-secondary';
  return 'bi-lightning text-muted';
}

/** Card listing the events of one aggregate, replayed from the Axon Event Store. */
@Component({
  selector: 'app-event-history',
  imports: [DatePipe, JsonPipe],
  templateUrl: './event-history.html',
})
export class EventHistory {
  readonly title = input.required<string>();
  readonly events = input<StoredEvent[]>([]);
  readonly loading = input(false);
  readonly error = input<string | null>(null);
  readonly closed = output<void>();

  protected readonly iconOf = eventIcon;
}
