import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { PagoPremium } from './pago-premium';
import { PerfilService } from '../perfil.service';
import { MetodoPagoService } from '../../cliente/metodo-pago.service';
import { AuthService } from '../../core/auth.service';

describe('HU-18 pago Premium', () => {
  it('CP-TAR-16 bloquea la tarjeta heredada y muestra su referencia y máscara', async () => {
    TestBed.configureTestingModule({ providers: [
      provideRouter([]),
      { provide: PerfilService, useValue: { precioPremium: () => of({ importe: 4.99 }) } },
      { provide: MetodoPagoService, useValue: { listar: () => of([
        { id: 'heredada', titular: 'Prueba', ultimosDigitos: '4242', caducidad: '12/99', pendienteRegistro: true },
      ]) } },
      { provide: AuthService, useValue: {} },
    ] });
    const fixture = TestBed.createComponent(PagoPremium);
    await fixture.whenStable();
    const radio: HTMLInputElement = fixture.nativeElement.querySelector('input[type=radio]');
    expect(radio.disabled).toBe(true);
    expect(radio.checked).toBe(false);
    expect(fixture.nativeElement.textContent).toContain('**** **** **** 4242');
    expect(fixture.nativeElement.textContent).toContain('Referencia: heredada');
    expect(fixture.nativeElement.textContent).toContain('Pendiente de volver a registrar');
  });
});
