import { Routes } from '@angular/router';
import { HomeComponent } from './features/home/home';
import { LoginComponent } from './features/auth/login/login';
import { DeTaiListComponent } from './features/de-tai/de-tai-list';
import { DotNckhListComponent } from './features/dot-nckh/dot-nckh-list';
import { GiangVienListComponent } from './features/user/giang-vien-list';
import { SinhVienListComponent } from './features/user/sinh-vien-list';
import { HoiDongListComponent } from './features/hoi-dong/hoi-dong-list';
import { ChamDiemComponent } from './features/cham-diem/cham-diem';
import { ThongKeComponent } from './features/thong-ke/thong-ke';
import { TaiLieuComponent } from './features/tai-lieu/tai-lieu';
import { CongViecComponent } from './features/cong-viec/cong-viec';
import { ChatComponent } from './features/chat/chat';
import { authGuard } from './core/guards/auth.guard';

export const routes: Routes = [
  { path: '', component: HomeComponent },
  { path: 'auth/login', component: LoginComponent },
  { path: 'login', redirectTo: 'auth/login', pathMatch: 'full' },
  { path: 'de-tai', component: DeTaiListComponent },
  { path: 'dot-nckh', component: DotNckhListComponent },
  { path: 'giang-vien', component: GiangVienListComponent, canActivate: [authGuard] },
  { path: 'sinh-vien', component: SinhVienListComponent, canActivate: [authGuard] },
  { path: 'hoi-dong', component: HoiDongListComponent, canActivate: [authGuard] },
  { path: 'cham-diem', component: ChamDiemComponent, canActivate: [authGuard] },
  { path: 'thong-ke', component: ThongKeComponent },
  { path: 'tai-lieu', component: TaiLieuComponent },
  { path: 'cong-viec', component: CongViecComponent, canActivate: [authGuard] },
  { path: 'chat', component: ChatComponent, canActivate: [authGuard] },
  { path: '**', redirectTo: '' }
];
