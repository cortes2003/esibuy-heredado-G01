import { environment } from '../../environments/environment';
import { InjectionToken } from '@angular/core';

// Origen del backend por entorno: HTTP habitual o HTTPS local 8443.
// El interceptor conserva credenciales y CSRF en ambos modos.
export const API_URL = new InjectionToken<string>('API_URL', {
  providedIn: 'root',
  factory: () => environment.apiUrl,
});
