import { Component, Input as AngularInput } from '@angular/core';

@Component({
  selector: 'app-input',
  templateUrl: './input.html',
  styleUrl: './input.css',
})
export class Input {
  @AngularInput() label = '';
  @AngularInput() hint = '';
  @AngularInput() error = '';
  @AngularInput() type = 'text';
  @AngularInput() placeholder = '';
  @AngularInput() value = '';
}
