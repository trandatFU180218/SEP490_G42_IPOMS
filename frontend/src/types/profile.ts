export interface PersonalProfile {
  id: number; fullName: string; username: string; email: string; phone: string; avatarUrl: string;
  employeeCode: string; dealerId: number | null; branchId: number | null; roles: string[]; version: number;
}
export interface ProfileChanges { fullName: string; phone: string; avatarUrl: string; version: number }
