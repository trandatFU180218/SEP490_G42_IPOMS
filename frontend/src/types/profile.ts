/**
 * Personal profile (UC-AU-04, GET /auth/profile since develop ecb45be): staff see their employee code and department, dealer and
 * branch accounts the name, code and address of their dealer or branch.
 */
export interface PersonalProfile {
  id: number; fullName: string; username: string; email: string; phone: string; avatarUrl: string;
  employeeCode: string; dealerId: number | null; branchId: number | null; roles: string[]; version: number;
  department?: string | null; organizationName?: string | null; organizationCode?: string | null; organizationAddress?: string | null;
}
/** UC-AU-05 (GBR-AU-02): only the phone number can be changed; version for the conflict check (MSG-AU-03). */
export interface ProfileChanges { phone: string; version: number }
