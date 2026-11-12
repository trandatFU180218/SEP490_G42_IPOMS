// Options và Ràng buộc dữ liệu trích xuất từ file Excel "Copy of đơn đặt RX excel trên PM.xlsx"

import { ADDITIONAL_SERVICE_CATALOG } from './legacyServices.mjs';
export { ADDITIONAL_SERVICE_CATALOG, ADDITIONAL_SERVICE_BY_VALUE } from './legacyServices.mjs';

// Legacy fallback only. New-order tariffs are fetched from /api/service-catalog.
// Keep these for orders created before immutable pricing snapshots existed.

export const RX_OPTIONS = {
  // II. Phôi tròng, chiết suất & màng phủ
  material: [
    'UV care',
    'Blue Care',
    'Tokai',
  ],

  photochromic_feature: [
    'Light Adapt (Đổi màu vật liệu)',
    'Active Spin (Đổi màu màng phủ)',
    'Transition GenS (với 1.53)',
  ],

  photochromic_color: [
    'Gray (Xám)',
    'Green (Xanh lá)',
    'Brown (Nâu)',
  ],

  coating: [
    'Coat One',
    'Hydro Crystal',
    'Hydro Diamond',
    'Blue Relax',
    'Drive Xpro',
  ],

  polar_x: [
    'Gray (Xám)',
    'Green (Xanh lá)',
    'Brown (Nâu)',
  ],

  // III. Loại tròng, thiết kế & vùng chuyển tiếp
  lens_type: [
    'Đơn Tròng (SV)',
    'Hai Tròng (BF)',
    'Đa tròng Freeform truyền thống',
    'Đa tròng Parabolic',
    'Đa tròng Phi công',
    'Đa tròng Life Style',
  ],

  priority_vision_zone: [
    'Near (Gần)',
    'Far (Xa)',
    'Balanced (Cân bằng)',
  ],

  // V. Thông số gọng kính
  frame_type: [
    'Khung (Full Rim)',
    'Khoan (Rimless)',
    'Xẻ cước (Half Rim)',
    'Gọng thể thao (Wrap)',
  ],

  lens_shape: [
    'Tròn',
    'Oval',
    'Vuông',
    'Đa giác',
    'Mắt mèo',
  ],

  // VI. Nhuộm màu & dịch vụ
  tinting_type: [
    '1 Màu (Solid)',
    '2 Màu (Gradient)',
    'Theo mẫu màu gửi về nhà máy',
    'Theo ảnh chụp qua nhóm đặt hàng',
  ],

  additional_services: ADDITIONAL_SERVICE_CATALOG.map(({ value }) => value),
};

// Ràng buộc 1: Vật liệu tròng -> Danh sách Chiết suất (Index)
export const MATERIAL_INDEX_MAP = {
  'UV care': [
    '1.50',
    '1.53 TRIVEX',
    '1.56',
    '1.60 MR-8',
    '1.60 PMX',
    '1.67 MR-7',
    '1.74 MR-10',
  ],
  'Blue Care': [
    '1.53 TRIVEX',
    '1.56',
    '1.60 MR-8',
    '1.67 MR-7',
    '1.74 MR-10',
  ],
  'Tokai': [
    '1.60 MR-8',
    '1.70',
    '1.60 Lutina',
    '1.67 Lutina',
  ],
};

// Ràng buộc 2: Loại tròng -> Danh sách Thiết kế tròng
export const LENS_TYPE_DESIGN_MAP = {
  'Đơn tròng': [
    'Pure View',
    'Signature',
    'MyoKids',
  ],
  'Hai tròng': [
    'Flat top',
    'Round top',
  ],
  'Đa tròng Freeform truyền thống': [
    'Eco',
    'Comfort',
    'Comfort Pro',
    'Comfort Pro+',
  ],
  'Đa tròng Parabolic': [
    'Parabolic HD Life',
    'Parabolic HD Sport',
    'Parabolic HD Office',
    'Parabolic HD Driving',
  ],
  'Đa tròng Phi công': [
    'Trên Hai tròng - dưới đa tròng',
    'Trên Đa tròng - dưới Hai tròng',
    'Đa tròng hai ADD',
  ],
  'Đa tròng Life Style': [
    'Office',
    'Easy Life',
    'Digital Smart Boost',
    'Dynamic Sport',
    'Dynamic Drive',
    'Trifocal',
  ],
};

// Helper chuẩn hóa chuỗi khóa tra cứu
export const normalizeKey = (str) => {
  if (!str) return '';
  return String(str)
    .trim()
    .toLowerCase()
    .normalize('NFC')
    .replace(/\s*\([^)]*\)/g, '')
    .trim();
};

export const isSingleVisionLensType = (lensType) => {
  const normalized = normalizeKey(lensType);
  return normalized === 'đơn tròng' || normalized === 'don trong' || normalized === 'sv';
};

// Helper: Lấy danh sách chiết suất hợp lệ theo vật liệu đã chọn
export const getAvailableIndexes = (material) => {
  if (!material) return [];
  if (MATERIAL_INDEX_MAP[material]) return MATERIAL_INDEX_MAP[material];

  const norm = normalizeKey(material);
  for (const [key, val] of Object.entries(MATERIAL_INDEX_MAP)) {
    if (normalizeKey(key) === norm || norm.includes(normalizeKey(key))) {
      return val;
    }
  }
  return [];
};

// Helper: Lấy danh sách thiết kế hợp lệ theo loại tròng đã chọn
export const getAvailableDesigns = (lensType) => {
  if (!lensType) return [];
  if (LENS_TYPE_DESIGN_MAP[lensType]) return LENS_TYPE_DESIGN_MAP[lensType];

  const norm = normalizeKey(lensType);
  for (const [key, val] of Object.entries(LENS_TYPE_DESIGN_MAP)) {
    const normKey = normalizeKey(key);
    if (normKey === norm || norm.includes(normKey) || normKey.includes(norm)) {
      return val;
    }
  }

  // Fallbacks cho các từ khóa đặc thù
  if (norm.includes('đơn tròng') || norm.includes('don trong') || norm.includes('sv')) {
    return LENS_TYPE_DESIGN_MAP['Đơn tròng'];
  }
  if (norm.includes('hai tròng') || norm.includes('hai trong') || norm.includes('bf')) {
    return LENS_TYPE_DESIGN_MAP['Hai tròng'];
  }
  if (norm.includes('truyền thống') || norm.includes('freeform') || norm.includes('tiêu chuẩn')) {
    return LENS_TYPE_DESIGN_MAP['Đa tròng Freeform truyền thống'];
  }
  if (norm.includes('parabolic')) {
    return LENS_TYPE_DESIGN_MAP['Đa tròng Parabolic'];
  }
  if (norm.includes('phi công') || norm.includes('phi cong')) {
    return LENS_TYPE_DESIGN_MAP['Đa tròng Phi công'];
  }
  if (norm.includes('life style') || norm.includes('lifestyle')) {
    return LENS_TYPE_DESIGN_MAP['Đa tròng Life Style'];
  }
  if (norm.includes('đa tròng') || norm.includes('da trong') || norm.includes('pro')) {
    return LENS_TYPE_DESIGN_MAP['Đa tròng Freeform truyền thống'];
  }

  return [];
};

// Helper: Kiểm tra loại tròng có được hiển thị Vùng nhìn ưu tiên hay không (Chỉ Đa tròng Freeform truyền thống)
export const hasPriorityVisionZone = (lensType) => {
  if (!lensType) return false;
  const norm = normalizeKey(lensType);
  return (
    norm.includes('truyền thống') ||
    norm.includes('freeform') ||
    norm === 'đa tròng freeform truyền thống' ||
    norm === 'đa tròng tiêu chuẩn'
  );
};

// Helper: Kiểm tra loại tròng có hỗ trợ Corridor hay không (Các loại Đa tròng)
export const hasCorridor = (lensType) => {
  if (!lensType) return false;
  const norm = normalizeKey(lensType);
  if (norm.includes('đơn tròng') || norm.includes('don trong') || norm.includes('hai tròng') || norm.includes('hai trong')) {
    return false;
  }
  return (
    norm.includes('đa tròng') ||
    norm.includes('da trong') ||
    norm.includes('parabolic') ||
    norm.includes('phi công') ||
    norm.includes('life style') ||
    norm.includes('freeform')
  );
};
