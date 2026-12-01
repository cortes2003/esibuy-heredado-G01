import { TestBed } from '@angular/core/testing';
import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { of } from 'rxjs';
import { API_URL } from './api';
import { AuthService } from './auth.service';
import { apiInterceptor } from './api.interceptor';
import { environment } from '../../environments/environment.https';

describe('CP-INF API HTTPS', () => {
  beforeEach(() => TestBed.configureTestingModule({ providers: [
    provideHttpClient(withInterceptors([apiInterceptor])), provideHttpClientTesting(),
    { provide: API_URL, useValue: environment.apiUrl },
    { provide: AuthService, useValue: { tokenCsrf: () => of({ headerName: 'X-CSRF-TOKEN', token: 'prueba' }) } },
  ] }));
  afterEach(() => TestBed.inject(HttpTestingController).verify());
  it('CP-INF-03 conserva credenciales y CSRF en HTTPS 8443', () => {
    expect(environment.apiUrl).toBe('https://localhost:8443');
    TestBed.inject(HttpClient).post(`${environment.apiUrl}/api/carrito`, {}).subscribe();
    const peticion = TestBed.inject(HttpTestingController).expectOne('https://localhost:8443/api/carrito');
    expect(peticion.request.withCredentials).toBe(true);
    expect(peticion.request.headers.get('X-CSRF-TOKEN')).toBe('prueba');
    peticion.flush({});
  });
  it('CP-INF-04 no envia credenciales a otro origen', () => {
    TestBed.inject(HttpClient).get('https://otro.example/datos').subscribe();
    const peticion = TestBed.inject(HttpTestingController).expectOne('https://otro.example/datos');
    expect(peticion.request.withCredentials).toBe(false);
    expect(peticion.request.headers.has('X-CSRF-TOKEN')).toBe(false);
    peticion.flush({});
  });
});
