
import { TestBed } from '@angular/core/testing';

import { API_URL as API_URL_TOKEN } from './api';
import { API_URL as API_ENDPOINT } from '../api.config';
import { environment } from '../../environments/environment';
import { environment as httpsEnvironment } from '../../environments/environment.https';

describe('HU-11 - configuración de URL del backend', () => {

  it('obtiene la URL del backend desde el entorno de Angular', () => {
    TestBed.configureTestingModule({});

    expect(TestBed.inject(API_URL_TOKEN)).toBe(environment.apiUrl);
  });

  it('construye la ruta API a partir del entorno', () => {
    expect(API_ENDPOINT).toBe(`${environment.apiUrl}/api`);
  });

  it('configura HTTPS para el emulador Android', () => {
    expect(httpsEnvironment.apiUrl).toBe('https://localhost:8443');
    expect(httpsEnvironment.apiUrl.startsWith('https://')).toBe(true);
  });

});
