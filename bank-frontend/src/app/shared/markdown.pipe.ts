import { Pipe, PipeTransform } from '@angular/core';
import { marked } from 'marked';

/**
 * Renders the Markdown returned by the assistant (tables, lists, bold...) as HTML.
 * The result is bound with [innerHTML], so Angular's DomSanitizer still strips any unsafe markup.
 */
@Pipe({ name: 'markdown' })
export class MarkdownPipe implements PipeTransform {
  transform(value: string | null | undefined): string {
    if (!value) {
      return '';
    }
    return marked.parse(value, { gfm: true, breaks: true, async: false });
  }
}
