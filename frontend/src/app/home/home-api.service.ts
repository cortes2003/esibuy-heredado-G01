import { API_URL } from '../api.config';
import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { HomeInfo } from './home-info';

const HOME_API_URL = `${API_URL}/public/home`;

@Injectable({ providedIn: 'root' })
export class HomeApiService {
  private readonly http = inject(HttpClient);

  getHomeInfo(): Observable<HomeInfo> {
    return this.http.get<HomeInfo>(HOME_API_URL);
  }
}
