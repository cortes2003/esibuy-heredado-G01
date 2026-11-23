import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { of } from 'rxjs';

import { AuthService } from '../../core/auth.service';
import { DatosPerfil, PerfilService } from '../perfil.service';
import { EditarPerfil } from './editar-perfil';

const PERFIL: DatosPerfil = {
  id: '64b7f0c2a1b2c3d4e5f60001',
  email: 'ana@ejemplo.es',
  rol: 'CLIENTE',
  nombre: 'Ana',
  apellidos: 'García',
  dni: '12345678Z',
  telefono: '612345678',
  fechaNacimiento: '2000-05-15',
  avatar: 'avatar-01',
  nombreComercial: null,
  sede: null,
};

describe('CP-FAV-04: edición de datos personales separada de las categorías favoritas', () => {
  let fixture: ComponentFixture<EditarPerfil>;
  let perfil: {
    obtener: ReturnType<typeof vi.fn>;
    avatares: ReturnType<typeof vi.fn>;
    modificar: ReturnType<typeof vi.fn>;
    obtenerCategoriasFavoritas: ReturnType<typeof vi.fn>;
    guardarCategoriasFavoritas: ReturnType<typeof vi.fn>;
  };

  beforeEach(() => {
    perfil = {
      obtener: vi.fn(() => of(PERFIL)),
      avatares: vi.fn(() => of(['avatar-01', 'avatar-02'])),
      modificar: vi.fn(() => of(PERFIL)),
      obtenerCategoriasFavoritas: vi.fn(),
      guardarCategoriasFavoritas: vi.fn(),
    };
    TestBed.configureTestingModule({
      imports: [EditarPerfil],
      providers: [
        provideRouter([]),
        { provide: PerfilService, useValue: perfil },
        {
          provide: AuthService,
          useValue: { restaurarSesion: vi.fn().mockResolvedValue(undefined) },
        },
      ],
    });
    vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);
    fixture = TestBed.createComponent(EditarPerfil);
    fixture.detectChanges();
  });

  it('mantiene el selector en Mi perfil y carga aquí únicamente los datos personales', () => {
    expect(fixture.nativeElement.querySelector('#titulo-categorias')).toBeNull();
    expect(fixture.nativeElement.querySelector('a[href="/perfil"]')).not.toBeNull();
    expect(perfil.obtenerCategoriasFavoritas).not.toHaveBeenCalled();
    expect(perfil.guardarCategoriasFavoritas).not.toHaveBeenCalled();
    expect(perfil.obtener).toHaveBeenCalledOnce();
  });

  it('guarda los datos personales y vuelve al perfil sin enviar categorías favoritas', async () => {
    const nombre: HTMLInputElement = fixture.nativeElement.querySelector('#nombre');
    nombre.value = 'Otro nombre';
    nombre.dispatchEvent(new Event('input', { bubbles: true }));

    fixture.nativeElement
      .querySelector('form')
      .dispatchEvent(new Event('submit', { bubbles: true, cancelable: true }));
    fixture.detectChanges();
    await fixture.whenStable();

    expect(perfil.modificar).toHaveBeenCalledWith(
      expect.objectContaining({ nombre: 'Otro nombre' }),
    );
    expect(perfil.guardarCategoriasFavoritas).not.toHaveBeenCalled();
    expect(TestBed.inject(Router).navigateByUrl).toHaveBeenCalledWith('/perfil');
  });
});
