-- =====================================================================================
-- IPOMS – SCHEMA CSDL ĐẦY ĐỦ (bản gộp, dùng để đối chiếu với tài liệu thiết kế / ERD)
-- Sinh ngày   : 28/11/2026, từ nhánh thanglm
-- Nguồn       : chạy lần lượt docker/init-db/01..14 trên MySQL 8.4 sạch rồi mysqldump --no-data.
--               Đây là schema THẬT, không gõ tay; trùng với DB Docker dựng từ docker/init-db.
--               14 gộp 2 migration cũ: dealer.phone UNIQUE (UC-SL-03), rx_order.warranty_request_id
--               chỉ là index thường (1 yêu cầu bảo hành có nhiều đơn, UC-CS-14).
-- Lưu ý       : DB staging tạo trước khi có init-db 14 cần chạy docs/db/workbench/14-*.sql một lần.
--               06/12: thêm tay theo init-db 18 (dealer.verified_by / verified_at + dealer_aud), kiểm bằng
--               SHOW CREATE TABLE trên MySQL 8.0 sau khi chạy 15, 16, 18. Seed quyền CREDIT_REQUEST_VIEW (id 22) nằm ở
--               init-db 18; file này không chứa seed permission / role_permission.
--               docs/db/Migrate_Account_Setup_Token.sql KHÔNG gộp: không entity nào dùng bảng account_setup_token.
--               10–11/12: thêm theo init-db 17 (std_minutes_applied), 19 (cột phạm vi mắt của Rework / Remake) và
--               20 (tint_type, is_photochromic, photochromic_required, CHECK price_unit có ORDER, bảng rx_order_service).
--               21/12: thêm theo init-db 22 (4 index cột ngày cho truy vấn báo cáo).
--               Kiểm: DB dựng từ file này có đủ mọi cột mà entity khai báo.
-- Thống kê    : 85 bảng (65 nghiệp vụ + kỹ thuật, 20 bảng *_aud),
--               174 khoá ngoại, 130 CHECK, không view / trigger / procedure.
-- Quy ước     : MySQL 8.4, InnoDB, utf8mb4_0900_ai_ci; DATETIME giờ VN (+07:00, không offset);
--               tiền DECIMAL(15,0) VND đã gồm VAT; bảng có cột `version` dùng optimistic lock.
-- Ký hiệu quan hệ: 'A.x -> B.id [N : 1]' = nhiều dòng A trỏ tới 1 dòng B;
--               [1 : 1] = cột FK cũng UNIQUE; 'tuỳ chọn' = cột FK cho phép NULL (0..1).
-- Import      : vào schema RỖNG. Bảng xếp theo module nên tắt FOREIGN_KEY_CHECKS khi tạo.
-- =====================================================================================

-- -------------------------------------------------------------------------------------
-- MỤC LỤC BẢNG THEO MODULE
-- -------------------------------------------------------------------------------------
-- A. TÀI KHOẢN & PHÂN QUYỀN (6)
--    user_account               Login account of every web user: staff, dealer head office, branch (UC-AU, UC-SA-02).
--    role                       Business role (10 seeded roles of section 4.1).
--    permission                 Permission code checked by the API (@PreAuthorize).
--    user_role                  Roles held by a user account (N-N).
--    role_permission            Permissions granted to a role (N-N).
--    employee                   Internal staff; production workers may have no web account and sign in at stations with code + PIN.
-- B. ĐẠI LÝ, CÔNG NỢ & PHÊ DUYỆT (5)
--    dealer                     B2B customer (optical shop or chain).
--    branch                     Delivery point of a dealer with its own ordering account (GBR-SL-05).
--    sales_assignment           History of the Sales in charge of a dealer; exactly one current row (DR-18).
--    credit_request             Release an order held On Hold - Credit or raise a credit limit; decided by the Accountant or the Director (DR-21, UC-AC-07).
--    approval_request           Director approval: new dealer terms, order discount above the maximum, preferential warranty remake price (DR-25).
-- C. DANH MỤC TRÒNG, PHÔI & DỊCH VỤ (19)
--    brand                      Lens and blank brand (lookup).
--    lens_design                Lens design, e.g. Smart Thin (lookup).
--    vision_zone                Vision zone / visual priority (lookup).
--    lens_material              Lens material (lookup).
--    lens_color                 Lens colour (lookup).
--    color_feature              Photochromic / polarised feature (lookup).
--    lens_type                  SV / BF / PAL (lookup).
--    refractive_index           Index with its commercial name, e.g. 1.60 MR-8 (lookup).
--    coating                    Coating of a lens product; has_ar_coat pre-selects stage 4 when the Lab Leader sets the order stages (GBR-LL-10).
--    catalog_import             One imported version of the lens catalog (FILE-01) or the blank list and conversion table (FILE-05).
--    lens_product               Finished RX lens (SKU) that dealers can order; current prices live here, NULL price = 'x'.
--    blank                      Semi-finished blank of one import version (FILE-05, UC-SA-14).
--    lens_blank_conversion      Blanks a finished lens can be made from, per import version (GBR-SA-01).
--    technical_limit            Producible range per lens type x index (V.3.1); design set only for Smart Thin rows (V5, UC-SA-09).
--    service_group              Group of additional services (lookup).
--    additional_service         Additional service with its current price (UC-SA-10).
--    service_rule               Compatibility of a service; a service without rules fits all lenses (SC-08).
--    price_list                 Price list version; publishing copies its prices to lens_product / additional_service (UC-SA-07, UC-SA-08).
--    price_list_item            Price of one lens product or one service in a version.
-- D. ĐƠN RX & GIAO HÀNG (11)
--    order_status               The 13 order statuses of Table 2.7 (Rejected merged into Returned).
--    rx_order                   RX order of a dealer or branch, placed by the dealer, the branch or the Sales.
--    order_status_history       Every status change of an order (DR-11).
--    order_item                 One lens line of an order (a pair or a single lens of one product).
--    order_eye                  Prescription of one eye (R or L) of an order item; OD/OS never used (DR-04, DR-05).
--    order_item_service         Additional service added to an order item with its price snapshot (DR-06).
--    recall_request             Recall of an order before production, decided by CS/Lab (UC-DE-03, UC-CS-02).
--    reason_category            Standard reasons why an order cannot be produced (UC-LL-03).
--    cannot_produce_report      Lab Leader's report that an order or item cannot be produced; CS/Lab then rejects the order (UC-LL-03, UC-CS-12).
--    delivery                   One shipment of complete pairs (DR-13, DR-14, UC-CS-03, UC-CS-08).
--    delivery_item              Pairs of an order item included in a shipment.
-- E. SẢN XUẤT & QC (12)
--    production_stage           The 5 production stages (A9); seeded, only steps and flags are edited (GBR-SA-07).
--    production_step            Steps of a stage with standard minutes (UC-SA-15).
--    rx_order_stage             Stages set by the Lab Leader for an order after accepting it (UC-LL-01, GBR-LL-10); every JOB of the order follows them in stage_no order. Stages 1, 2, 3 and 5 are required, stage 4 AR Coat is optional (checked by the server).
--    production_job             One production attempt of an order item under a LensWare JOB: original, remake or warranty remake.
--    job_lens                   One lens (eye) produced in a job, with the blank used and its item status.
--    coating_batch              Group of jobs coated together at stage 3 or 4, started and completed by one worker (GBR-WK-01).
--    stage_execution            One execution of a stage of a job by one worker (DR-11, Table 2.9); a rework is a new row.
--    qc_inspection              One QC1 or QC2 inspection of a lens (UC-QC-01, UC-QC-02); never overwritten.
--    defect_group               The 8 defect groups of the factory's defect report (GBR-QC-11); seeded, only renamed.
--    defect_code                Defect code within a group (UC-SA-16, GBR-SA-08); used codes are deactivated, never deleted.
--    defect_report              Defect of one or both lenses of a JOB reported by QC or a worker, with the responsible stage and worker (UC-QC-02, UC-WK-03, GBR-QC-07).
--    lab_disposition            Lab Leader's decision on a defect report: Rework, Remake or Cancelled (Table 2.11, UC-LL-08).
-- F. BẢO HÀNH (2)
--    warranty_ticket            Warranty record of a delivered order, created at Success Delivery or by CS/Lab (UC-CS-03, UC-CS-04); end date = delivered date + 12 months, not stored.
--    warranty_request           Claim on a lens of a delivered order (Table 2.12): RequestStatus + ProcessingStatus.
-- G. THANH TOÁN (2)
--    payment_request            Payment by bank transfer: created by Sales, evidence submitted, confirmed by the Accountant (UC-SL-07..10, UC-AC-08..10).
--    payment_allocation         Part of a confirmed payment allocated to a delivered order, oldest due date first (DR-17, GBR-AC-09).
-- H. DÙNG CHUNG (3)
--    code_sequence              Counters for business codes: order code per month (GBR-CM-16) and other codes per month or per day (GBR-CM-28). Incremented atomically with INSERT ... ON DUPLICATE KEY UPDATE last_seq = LAST_INSERT_ID(last_seq + 1).
--    attachment                 File uploaded as proof or evidence; owned by exactly one record.
--    system_parameter           Configurable value used by the business rules (DR-26, UC-SA-13, GBR-SA-06).
-- T. KỸ THUẬT (token, đăng nhập, Envers) (4)
--    refresh_token              Refresh token of a web session; revoked on logout or lock (GBR-AU-01).
--    auth_event                 Sign-in, lock, password and export events (append-only log; no FK on purpose).
--    audit_revision             Hibernate Envers revision (one per business transaction); *_AUD tables are generated by Envers.
--    audit_revision_entity      Entities changed in an Envers revision.
-- Z. LỊCH SỬ THAY ĐỔI (Hibernate Envers *_aud) (20)
--    additional_service_aud, approval_request_aud, credit_request_aud, dealer_aud, defect_code_aud, defect_group_aud, employee_aud, lens_product_aud, payment_request_aud, permission_aud, price_list_aud, price_list_item_aud, production_step_aud, role_aud, role_permission_aud, sales_assignment_aud, system_parameter_aud, technical_limit_aud, user_account_aud, user_role_aud

-- -------------------------------------------------------------------------------------
-- BẢNG NỐI NHIỀU-NHIỀU (N : N)
-- -------------------------------------------------------------------------------------
--    delivery_item             nối delivery <-> order_item
--    order_item_service        nối additional_service <-> order_item
--    rx_order_service          nối additional_service <-> rx_order (dịch vụ tính một lần theo đơn)
--    role_permission           nối permission <-> role
--    rx_order_stage            nối production_stage <-> rx_order
--    user_role                 nối role <-> user_account

-- -------------------------------------------------------------------------------------
-- DANH SÁCH QUAN HỆ (mọi khoá ngoại, trừ bảng *_aud -> audit_revision)
-- -------------------------------------------------------------------------------------
-- [A] TÀI KHOẢN & PHÂN QUYỀN
--    user_account.created_by -> user_account.id  [N : 1, tuỳ chọn (NULL được)]
--    user_account.updated_by -> user_account.id  [N : 1, tuỳ chọn (NULL được)]
--    role.base_role_id -> role.id  [N : 1, tuỳ chọn (NULL được)]
--    user_role.assigned_by -> user_account.id  [N : 1, tuỳ chọn (NULL được)]
--    user_role.role_id -> role.id  [N : 1, bắt buộc]
--    user_role.user_id -> user_account.id  [N : 1, bắt buộc]
--    role_permission.permission_id -> permission.id  [N : 1, bắt buộc]
--    role_permission.role_id -> role.id  [N : 1, bắt buộc]
--    employee.created_by -> user_account.id  [N : 1, tuỳ chọn (NULL được)]
--    employee.updated_by -> user_account.id  [N : 1, tuỳ chọn (NULL được)]
--    employee.user_id -> user_account.id  [1 : 1, tuỳ chọn (NULL được)]
-- [B] ĐẠI LÝ, CÔNG NỢ & PHÊ DUYỆT
--    dealer.created_by -> user_account.id  [N : 1, bắt buộc]
--    dealer.head_office_user_id -> user_account.id  [1 : 1, bắt buộc]
--    dealer.updated_by -> user_account.id  [N : 1, tuỳ chọn (NULL được)]
--    dealer.verified_by -> user_account.id  [N : 1, tuỳ chọn (NULL được)]
--    branch.created_by -> user_account.id  [N : 1, bắt buộc]
--    branch.dealer_id -> dealer.id  [N : 1, bắt buộc]
--    branch.updated_by -> user_account.id  [N : 1, tuỳ chọn (NULL được)]
--    branch.user_id -> user_account.id  [1 : 1, bắt buộc]
--    sales_assignment.assigned_by -> user_account.id  [N : 1, tuỳ chọn (NULL được)]
--    sales_assignment.dealer_id -> dealer.id  [N : 1, bắt buộc]
--    sales_assignment.sales_employee_id -> employee.id  [N : 1, bắt buộc]
--    credit_request.dealer_id -> dealer.id  [N : 1, bắt buộc]
--    credit_request.decided_by -> user_account.id  [N : 1, tuỳ chọn (NULL được)]
--    credit_request.requested_by -> user_account.id  [N : 1, tuỳ chọn (NULL được)]
--    credit_request.rx_order_id -> rx_order.id  [N : 1, tuỳ chọn (NULL được)]
--    approval_request.dealer_id -> dealer.id  [N : 1, tuỳ chọn (NULL được)]
--    approval_request.decided_by -> user_account.id  [N : 1, tuỳ chọn (NULL được)]
--    approval_request.requested_by -> user_account.id  [N : 1, bắt buộc]
--    approval_request.rx_order_id -> rx_order.id  [N : 1, tuỳ chọn (NULL được)]
--    approval_request.warranty_request_id -> warranty_request.id  [N : 1, tuỳ chọn (NULL được)]
-- [C] DANH MỤC TRÒNG, PHÔI & DỊCH VỤ
--    catalog_import.imported_by -> user_account.id  [N : 1, bắt buộc]
--    lens_product.brand_id -> brand.id  [N : 1, bắt buộc]
--    lens_product.catalog_import_id -> catalog_import.id  [N : 1, tuỳ chọn (NULL được)]
--    lens_product.coating_id -> coating.id  [N : 1, bắt buộc]
--    lens_product.color_feature_id -> color_feature.id  [N : 1, tuỳ chọn (NULL được)]
--    lens_product.created_by -> user_account.id  [N : 1, tuỳ chọn (NULL được)]
--    lens_product.lens_color_id -> lens_color.id  [N : 1, tuỳ chọn (NULL được)]
--    lens_product.lens_design_id -> lens_design.id  [N : 1, bắt buộc]
--    lens_product.lens_material_id -> lens_material.id  [N : 1, bắt buộc]
--    lens_product.lens_type_id -> lens_type.id  [N : 1, bắt buộc]
--    lens_product.refractive_index_id -> refractive_index.id  [N : 1, bắt buộc]
--    lens_product.updated_by -> user_account.id  [N : 1, tuỳ chọn (NULL được)]
--    lens_product.vision_zone_id -> vision_zone.id  [N : 1, bắt buộc]
--    blank.brand_id -> brand.id  [N : 1, bắt buộc]
--    blank.catalog_import_id -> catalog_import.id  [N : 1, bắt buộc]
--    blank.lens_material_id -> lens_material.id  [N : 1, bắt buộc]
--    blank.refractive_index_id -> refractive_index.id  [N : 1, bắt buộc]
--    lens_blank_conversion.blank_id -> blank.id  [N : 1, bắt buộc]
--    lens_blank_conversion.catalog_import_id -> catalog_import.id  [N : 1, bắt buộc]
--    lens_blank_conversion.lens_product_id -> lens_product.id  [N : 1, bắt buộc]
--    technical_limit.lens_design_id -> lens_design.id  [N : 1, tuỳ chọn (NULL được)]
--    technical_limit.lens_type_id -> lens_type.id  [N : 1, bắt buộc]
--    technical_limit.refractive_index_id -> refractive_index.id  [N : 1, bắt buộc]
--    technical_limit.updated_by -> user_account.id  [N : 1, tuỳ chọn (NULL được)]
--    additional_service.created_by -> user_account.id  [N : 1, tuỳ chọn (NULL được)]
--    additional_service.service_group_id -> service_group.id  [N : 1, bắt buộc]
--    additional_service.updated_by -> user_account.id  [N : 1, tuỳ chọn (NULL được)]
--    service_rule.additional_service_id -> additional_service.id  [N : 1, bắt buộc]
--    service_rule.lens_type_id -> lens_type.id  [N : 1, tuỳ chọn (NULL được)]
--    price_list.created_by -> user_account.id  [N : 1, bắt buộc]
--    price_list.published_by -> user_account.id  [N : 1, tuỳ chọn (NULL được)]
--    price_list_item.additional_service_id -> additional_service.id  [N : 1, tuỳ chọn (NULL được)]
--    price_list_item.lens_product_id -> lens_product.id  [N : 1, tuỳ chọn (NULL được)]
--    price_list_item.price_list_id -> price_list.id  [N : 1, bắt buộc]
-- [D] ĐƠN RX & GIAO HÀNG
--    rx_order.branch_id,dealer_id -> branch.id,dealer_id  [N : 1, tuỳ chọn (NULL được)]
--    rx_order.created_by -> user_account.id  [N : 1, bắt buộc]
--    rx_order.dealer_id -> dealer.id  [N : 1, bắt buộc]
--    rx_order.order_status_id -> order_status.id  [N : 1, bắt buộc]
--    rx_order.sales_employee_id -> employee.id  [N : 1, tuỳ chọn (NULL được)]
--    rx_order.warranty_request_id -> warranty_request.id  [N : 1, tuỳ chọn (NULL được)]
--    order_status_history.changed_by -> user_account.id  [N : 1, tuỳ chọn (NULL được)]
--    order_status_history.from_status_id -> order_status.id  [N : 1, tuỳ chọn (NULL được)]
--    order_status_history.rx_order_id -> rx_order.id  [N : 1, bắt buộc]
--    order_status_history.to_status_id -> order_status.id  [N : 1, bắt buộc]
--    order_item.lens_product_id -> lens_product.id  [N : 1, bắt buộc]
--    order_item.rx_order_id -> rx_order.id  [N : 1, bắt buộc]
--    order_eye.order_item_id -> order_item.id  [N : 1, bắt buộc]
--    order_item_service.additional_service_id -> additional_service.id  [N : 1, bắt buộc]
--    order_item_service.order_item_id -> order_item.id  [N : 1, bắt buộc]
--    recall_request.decided_by -> user_account.id  [N : 1, tuỳ chọn (NULL được)]
--    recall_request.requested_by -> user_account.id  [N : 1, bắt buộc]
--    recall_request.rx_order_id -> rx_order.id  [N : 1, bắt buộc]
--    cannot_produce_report.created_by -> user_account.id  [N : 1, bắt buộc]
--    cannot_produce_report.order_item_id -> order_item.id  [N : 1, tuỳ chọn (NULL được)]
--    cannot_produce_report.reason_category_id -> reason_category.id  [N : 1, bắt buộc]
--    cannot_produce_report.rx_order_id -> rx_order.id  [N : 1, bắt buộc]
--    delivery.confirmed_by -> user_account.id  [N : 1, tuỳ chọn (NULL được)]
--    delivery.created_by -> user_account.id  [N : 1, bắt buộc]
--    delivery_item.delivery_id -> delivery.id  [N : 1, bắt buộc]
--    delivery_item.order_item_id -> order_item.id  [N : 1, bắt buộc]
-- [E] SẢN XUẤT & QC
--    production_step.stage_id -> production_stage.id  [N : 1, bắt buộc]
--    rx_order_stage.rx_order_id -> rx_order.id  [N : 1, bắt buộc]
--    rx_order_stage.set_by -> user_account.id  [N : 1, bắt buộc]
--    rx_order_stage.stage_id -> production_stage.id  [N : 1, bắt buộc]
--    production_job.approved_by -> user_account.id  [N : 1, bắt buộc]
--    production_job.order_item_id -> order_item.id  [N : 1, bắt buộc]
--    production_job.parent_job_id -> production_job.id  [N : 1, tuỳ chọn (NULL được)]
--    production_job.warranty_request_id -> warranty_request.id  [1 : 1, tuỳ chọn (NULL được)]
--    job_lens.blank_id -> blank.id  [N : 1, bắt buộc]
--    job_lens.order_eye_id -> order_eye.id  [N : 1, bắt buộc]
--    job_lens.production_job_id -> production_job.id  [N : 1, bắt buộc]
--    coating_batch.stage_id -> production_stage.id  [N : 1, bắt buộc]
--    coating_batch.worker_id -> employee.id  [N : 1, bắt buộc]
--    stage_execution.coating_batch_id -> coating_batch.id  [N : 1, tuỳ chọn (NULL được)]
--    stage_execution.production_job_id -> production_job.id  [N : 1, bắt buộc]
--    stage_execution.stage_id -> production_stage.id  [N : 1, bắt buộc]
--    stage_execution.worker_id -> employee.id  [N : 1, tuỳ chọn (NULL được)]
--    qc_inspection.inspected_by -> employee.id  [N : 1, bắt buộc]
--    qc_inspection.job_lens_id -> job_lens.id  [N : 1, bắt buộc]
--    defect_code.defect_group_id -> defect_group.id  [N : 1, bắt buộc]
--    defect_code.updated_by -> user_account.id  [N : 1, tuỳ chọn (NULL được)]
--    defect_report.defect_code_id -> defect_code.id  [N : 1, bắt buộc]
--    defect_report.production_job_id -> production_job.id  [N : 1, bắt buộc]
--    defect_report.qc_inspection_id -> qc_inspection.id  [N : 1, tuỳ chọn (NULL được)]
--    defect_report.reported_by -> employee.id  [N : 1, bắt buộc]
--    defect_report.responsible_stage_id -> production_stage.id  [N : 1, bắt buộc]
--    defect_report.responsible_worker_id -> employee.id  [N : 1, tuỳ chọn (NULL được)]
--    lab_disposition.decided_by -> user_account.id  [N : 1, bắt buộc]
--    lab_disposition.defect_report_id -> defect_report.id  [1 : 1, bắt buộc]
--    lab_disposition.remake_job_id -> production_job.id  [1 : 1, tuỳ chọn (NULL được)]
--    lab_disposition.return_stage_id -> production_stage.id  [N : 1, tuỳ chọn (NULL được)]
-- [F] BẢO HÀNH
--    warranty_ticket.created_by -> user_account.id  [N : 1, tuỳ chọn (NULL được)]
--    warranty_ticket.deleted_by -> user_account.id  [N : 1, tuỳ chọn (NULL được)]
--    warranty_ticket.rx_order_id -> rx_order.id  [N : 1, bắt buộc]
--    warranty_request.defect_group_id -> defect_group.id  [N : 1, bắt buộc]
--    warranty_request.order_item_id -> order_item.id  [N : 1, bắt buộc]
--    warranty_request.qc_by -> employee.id  [N : 1, tuỳ chọn (NULL được)]
--    warranty_request.received_by -> user_account.id  [N : 1, tuỳ chọn (NULL được)]
--    warranty_request.released_by -> user_account.id  [N : 1, tuỳ chọn (NULL được)]
--    warranty_request.requested_by -> user_account.id  [N : 1, bắt buộc]
-- [G] THANH TOÁN
--    payment_request.cancelled_by -> user_account.id  [N : 1, tuỳ chọn (NULL được)]
--    payment_request.created_by -> user_account.id  [N : 1, bắt buộc]
--    payment_request.dealer_id -> dealer.id  [N : 1, bắt buộc]
--    payment_request.decided_by -> user_account.id  [N : 1, tuỳ chọn (NULL được)]
--    payment_request.evidence_submitted_by -> user_account.id  [N : 1, tuỳ chọn (NULL được)]
--    payment_allocation.payment_request_id -> payment_request.id  [N : 1, bắt buộc]
--    payment_allocation.rx_order_id -> rx_order.id  [N : 1, bắt buộc]
-- [H] DÙNG CHUNG
--    attachment.credit_request_id -> credit_request.id  [N : 1, tuỳ chọn (NULL được)]
--    attachment.dealer_id -> dealer.id  [N : 1, tuỳ chọn (NULL được)]
--    attachment.defect_report_id -> defect_report.id  [N : 1, tuỳ chọn (NULL được)]
--    attachment.delivery_id -> delivery.id  [N : 1, tuỳ chọn (NULL được)]
--    attachment.payment_request_id -> payment_request.id  [N : 1, tuỳ chọn (NULL được)]
--    attachment.rx_order_id -> rx_order.id  [N : 1, tuỳ chọn (NULL được)]
--    attachment.uploaded_by -> user_account.id  [N : 1, bắt buộc]
--    attachment.warranty_request_id -> warranty_request.id  [N : 1, tuỳ chọn (NULL được)]
--    system_parameter.updated_by -> user_account.id  [N : 1, tuỳ chọn (NULL được)]
-- [T] KỸ THUẬT (token, đăng nhập, Envers)
--    refresh_token.user_id -> user_account.id  [N : 1, bắt buộc]
--    audit_revision_entity.rev -> audit_revision.id  [N : 1, bắt buộc]
-- [Z] Mỗi bảng *_aud: rev -> audit_revision.id [N : 1, bắt buộc]

SET NAMES utf8mb4;
SET time_zone = '+07:00';
SET FOREIGN_KEY_CHECKS = 0;
CREATE DATABASE IF NOT EXISTS `ipoms` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE `ipoms`;

-- =====================================================================================
-- A. TÀI KHOẢN & PHÂN QUYỀN
-- =====================================================================================

-- ----- user_account: Login account of every web user: staff, dealer head office, branch (UC-AU, UC-SA-02).
--   Tham chiếu tới:
--     created_by -> user_account  [N : 1, tuỳ chọn]
--     updated_by -> user_account  [N : 1, tuỳ chọn]
--   Được tham chiếu bởi:
--     additional_service.created_by  [1 : N]
--     additional_service.updated_by  [1 : N]
--     approval_request.decided_by  [1 : N]
--     approval_request.requested_by  [1 : N]
--     attachment.uploaded_by  [1 : N]
--     branch.created_by  [1 : N]
--     branch.updated_by  [1 : N]
--     branch.user_id  [1 : 1]
--     cannot_produce_report.created_by  [1 : N]
--     catalog_import.imported_by  [1 : N]
--     credit_request.decided_by  [1 : N]
--     credit_request.requested_by  [1 : N]
--     dealer.created_by  [1 : N]
--     dealer.head_office_user_id  [1 : 1]
--     dealer.updated_by  [1 : N]
--     defect_code.updated_by  [1 : N]
--     delivery.confirmed_by  [1 : N]
--     delivery.created_by  [1 : N]
--     employee.created_by  [1 : N]
--     employee.updated_by  [1 : N]
--     employee.user_id  [1 : 1]
--     lab_disposition.decided_by  [1 : N]
--     lens_product.created_by  [1 : N]
--     lens_product.updated_by  [1 : N]
--     order_status_history.changed_by  [1 : N]
--     payment_request.cancelled_by  [1 : N]
--     payment_request.created_by  [1 : N]
--     payment_request.decided_by  [1 : N]
--     payment_request.evidence_submitted_by  [1 : N]
--     price_list.created_by  [1 : N]
--     price_list.published_by  [1 : N]
--     production_job.approved_by  [1 : N]
--     recall_request.decided_by  [1 : N]
--     recall_request.requested_by  [1 : N]
--     refresh_token.user_id  [1 : N]
--     rx_order.created_by  [1 : N]
--     rx_order_stage.set_by  [1 : N]
--     sales_assignment.assigned_by  [1 : N]
--     system_parameter.updated_by  [1 : N]
--     technical_limit.updated_by  [1 : N]
--     user_account.created_by  [1 : N]
--     user_account.updated_by  [1 : N]
--     user_role.assigned_by  [1 : N]
--     user_role.user_id  [1 : N]
--     warranty_request.received_by  [1 : N]
--     warranty_request.released_by  [1 : N]
--     warranty_request.requested_by  [1 : N]
--     warranty_ticket.created_by  [1 : N]
--     warranty_ticket.deleted_by  [1 : N]
CREATE TABLE `user_account` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `username` varchar(50) NOT NULL,
  `password_hash` varchar(100) NOT NULL COMMENT 'BCrypt',
  `email` varchar(100) DEFAULT NULL,
  `phone` varchar(15) DEFAULT NULL,
  `status` varchar(20) NOT NULL DEFAULT 'ACTIVE',
  `must_change_password` tinyint(1) NOT NULL DEFAULT '0',
  `failed_login_count` tinyint NOT NULL DEFAULT '0',
  `locked_until` datetime DEFAULT NULL,
  `last_login_at` datetime DEFAULT NULL,
  `auth_valid_after` datetime DEFAULT NULL COMMENT 'WHY: JWTs issued before this time are rejected after role/status/password/PIN administration.',
  `created_by` bigint DEFAULT NULL,
  `updated_by` bigint DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted_at` datetime DEFAULT NULL COMMENT 'soft delete (DR-08)',
  `version` int NOT NULL DEFAULT '0' COMMENT 'optimistic lock (JPA @Version)',
  `station_auth_valid_after` datetime DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_user_account_username` (`username`),
  UNIQUE KEY `uq_user_account_email` (`email`),
  KEY `fk_user_account_created_by` (`created_by`),
  KEY `fk_user_account_updated_by` (`updated_by`),
  CONSTRAINT `fk_user_account_created_by` FOREIGN KEY (`created_by`) REFERENCES `user_account` (`id`),
  CONSTRAINT `fk_user_account_updated_by` FOREIGN KEY (`updated_by`) REFERENCES `user_account` (`id`),
  CONSTRAINT `chk_user_account_failed` CHECK ((`failed_login_count` >= 0)),
  CONSTRAINT `chk_user_account_status` CHECK ((`status` in (_utf8mb4'ACTIVE',_utf8mb4'LOCKED',_utf8mb4'INACTIVE')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Login account of every web user: staff, dealer head office, branch (UC-AU, UC-SA-02).';

-- ----- role: Business role (10 seeded roles of section 4.1).
--   Tham chiếu tới:
--     base_role_id -> role  [N : 1, tuỳ chọn]
--   Được tham chiếu bởi:
--     role.base_role_id  [1 : N]
--     role_permission.role_id  [1 : N]
--     user_role.role_id  [1 : N]
CREATE TABLE `role` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `base_role_id` bigint DEFAULT NULL COMMENT 'WHY: immutable seeded role whose permissions are the ceiling for this custom role (UC-SA-01).',
  `code` varchar(30) NOT NULL,
  `name` varchar(100) NOT NULL,
  `description` varchar(255) DEFAULT NULL,
  `is_default` tinyint(1) NOT NULL DEFAULT '0' COMMENT 'WHY: distinguishes the ten protected SRS roles from administrator-created roles.',
  `is_active` tinyint(1) NOT NULL DEFAULT '1',
  `deleted_at` datetime DEFAULT NULL COMMENT 'WHY: custom roles use soft delete so assignments and audit history remain traceable.',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `version` int NOT NULL DEFAULT '0' COMMENT 'optimistic lock (JPA @Version)',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_role_code` (`code`),
  UNIQUE KEY `uq_role_name` (`name`),
  KEY `idx_role_base` (`base_role_id`),
  CONSTRAINT `fk_role_base_role` FOREIGN KEY (`base_role_id`) REFERENCES `role` (`id`),
  CONSTRAINT `chk_role_kind` CHECK ((((`is_default` = 1) and (`base_role_id` is null) and (`deleted_at` is null)) or ((`is_default` = 0) and (`base_role_id` is not null))))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Business role (10 seeded roles of section 4.1).';

-- ----- permission: Permission code checked by the API (@PreAuthorize).
--   Được tham chiếu bởi:
--     role_permission.permission_id  [1 : N]
CREATE TABLE `permission` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `code` varchar(60) NOT NULL,
  `name` varchar(150) NOT NULL,
  `permission_group` varchar(50) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_permission_code` (`code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Permission code checked by the API (@PreAuthorize).';

-- ----- user_role: Roles held by a user account (N-N).
--   Bảng nối N : N giữa role và user_account
--   Tham chiếu tới:
--     assigned_by -> user_account  [N : 1, tuỳ chọn]
--     role_id -> role  [N : 1]
--     user_id -> user_account  [N : 1]
CREATE TABLE `user_role` (
  `user_id` bigint NOT NULL,
  `role_id` bigint NOT NULL,
  `assigned_by` bigint DEFAULT NULL,
  `assigned_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`user_id`,`role_id`),
  KEY `fk_user_role_role` (`role_id`),
  KEY `fk_user_role_assigned_by` (`assigned_by`),
  CONSTRAINT `fk_user_role_assigned_by` FOREIGN KEY (`assigned_by`) REFERENCES `user_account` (`id`),
  CONSTRAINT `fk_user_role_role` FOREIGN KEY (`role_id`) REFERENCES `role` (`id`),
  CONSTRAINT `fk_user_role_user` FOREIGN KEY (`user_id`) REFERENCES `user_account` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Roles held by a user account (N-N).';

-- ----- role_permission: Permissions granted to a role (N-N).
--   Bảng nối N : N giữa permission và role
--   Tham chiếu tới:
--     permission_id -> permission  [N : 1]
--     role_id -> role  [N : 1]
CREATE TABLE `role_permission` (
  `role_id` bigint NOT NULL,
  `permission_id` bigint NOT NULL,
  PRIMARY KEY (`role_id`,`permission_id`),
  KEY `fk_role_permission_permission` (`permission_id`),
  CONSTRAINT `fk_role_permission_permission` FOREIGN KEY (`permission_id`) REFERENCES `permission` (`id`),
  CONSTRAINT `fk_role_permission_role` FOREIGN KEY (`role_id`) REFERENCES `role` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Permissions granted to a role (N-N).';

-- ----- employee: Internal staff; production workers may have no web account and sign in at stations with code + PIN.
--   Tham chiếu tới:
--     created_by -> user_account  [N : 1, tuỳ chọn]
--     updated_by -> user_account  [N : 1, tuỳ chọn]
--     user_id -> user_account  [1 : 1, tuỳ chọn]
--   Được tham chiếu bởi:
--     coating_batch.worker_id  [1 : N]
--     defect_report.reported_by  [1 : N]
--     defect_report.responsible_worker_id  [1 : N]
--     qc_inspection.inspected_by  [1 : N]
--     rx_order.sales_employee_id  [1 : N]
--     sales_assignment.sales_employee_id  [1 : N]
--     stage_execution.worker_id  [1 : N]
--     warranty_request.qc_by  [1 : N]
CREATE TABLE `employee` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` bigint DEFAULT NULL COMMENT 'web account, optional',
  `employee_code` varchar(20) NOT NULL,
  `sales_code` varchar(20) DEFAULT NULL COMMENT 'Sales only, used in the order code (GBR-CM-16)',
  `full_name` varchar(100) NOT NULL,
  `phone` varchar(15) DEFAULT NULL,
  `department` varchar(30) NOT NULL,
  `position` varchar(50) DEFAULT NULL,
  `pin_hash` varchar(100) DEFAULT NULL COMMENT 'BCrypt of the station PIN',
  `status` varchar(20) NOT NULL DEFAULT 'ACTIVE',
  `created_by` bigint DEFAULT NULL,
  `updated_by` bigint DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `version` int NOT NULL DEFAULT '0' COMMENT 'optimistic lock (JPA @Version)',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_employee_code` (`employee_code`),
  UNIQUE KEY `uq_employee_user` (`user_id`),
  UNIQUE KEY `uq_employee_sales_code` (`sales_code`),
  KEY `fk_employee_created_by` (`created_by`),
  KEY `fk_employee_updated_by` (`updated_by`),
  CONSTRAINT `fk_employee_created_by` FOREIGN KEY (`created_by`) REFERENCES `user_account` (`id`),
  CONSTRAINT `fk_employee_updated_by` FOREIGN KEY (`updated_by`) REFERENCES `user_account` (`id`),
  CONSTRAINT `fk_employee_user` FOREIGN KEY (`user_id`) REFERENCES `user_account` (`id`),
  CONSTRAINT `chk_employee_status` CHECK ((`status` in (_utf8mb4'ACTIVE',_utf8mb4'INACTIVE')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Internal staff; production workers may have no web account and sign in at stations with code + PIN.';

-- =====================================================================================
-- B. ĐẠI LÝ, CÔNG NỢ & PHÊ DUYỆT
-- =====================================================================================

-- ----- dealer: B2B customer (optical shop or chain).
--   Tham chiếu tới:
--     created_by -> user_account  [N : 1]
--     head_office_user_id -> user_account  [1 : 1]
--     updated_by -> user_account  [N : 1, tuỳ chọn]
--   Được tham chiếu bởi:
--     approval_request.dealer_id  [1 : N]
--     attachment.dealer_id  [1 : N]
--     branch.dealer_id  [1 : N]
--     credit_request.dealer_id  [1 : N]
--     payment_request.dealer_id  [1 : N]
--     rx_order.dealer_id  [1 : N]
--     sales_assignment.dealer_id  [1 : N]
CREATE TABLE `dealer` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `dealer_code` varchar(20) NOT NULL COMMENT 'TMP + digits until verified (DR-23)',
  `code_status` varchar(15) NOT NULL DEFAULT 'TO_VERIFY',
  `name` varchar(150) NOT NULL,
  `tax_code` varchar(13) DEFAULT NULL COMMENT 'required before ordering (DR-03)',
  `address` varchar(255) NOT NULL,
  `phone` varchar(15) NOT NULL,
  `email` varchar(100) NOT NULL,
  `contact_person` varchar(100) NOT NULL,
  `default_discount_pct` decimal(5,2) NOT NULL DEFAULT '0.00',
  `credit_limit` decimal(15,0) NOT NULL DEFAULT '5000000' COMMENT 'between min and max credit limit parameters (DR-20)',
  `payment_term_days` smallint DEFAULT NULL COMMENT 'NULL = default RX payment term (GBR-AC-06)',
  `status` varchar(20) NOT NULL DEFAULT 'PENDING_APPROVAL',
  `head_office_user_id` bigint NOT NULL,
  `created_by` bigint NOT NULL,
  `updated_by` bigint DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `version` int NOT NULL DEFAULT '0' COMMENT 'optimistic lock (JPA @Version)',
  `debt_note` varchar(500) DEFAULT NULL,
  `verified_by` bigint DEFAULT NULL COMMENT 'UC-AC-14: account that verified the official code; NULL before 18',
  `verified_at` datetime DEFAULT NULL COMMENT 'UC-AC-14: time the official code was saved; NULL before 18',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_dealer_code` (`dealer_code`),
  UNIQUE KEY `uq_dealer_head_office_user` (`head_office_user_id`),
  UNIQUE KEY `uq_dealer_phone` (`phone`),
  UNIQUE KEY `uq_dealer_tax_code` (`tax_code`),
  KEY `fk_dealer_created_by` (`created_by`),
  KEY `fk_dealer_updated_by` (`updated_by`),
  KEY `fk_dealer_verified_by` (`verified_by`),
  CONSTRAINT `fk_dealer_created_by` FOREIGN KEY (`created_by`) REFERENCES `user_account` (`id`),
  CONSTRAINT `fk_dealer_head_office_user` FOREIGN KEY (`head_office_user_id`) REFERENCES `user_account` (`id`),
  CONSTRAINT `fk_dealer_updated_by` FOREIGN KEY (`updated_by`) REFERENCES `user_account` (`id`),
  CONSTRAINT `fk_dealer_verified_by` FOREIGN KEY (`verified_by`) REFERENCES `user_account` (`id`),
  CONSTRAINT `chk_dealer_code_status` CHECK ((`code_status` in (_utf8mb4'TO_VERIFY',_utf8mb4'VERIFIED'))),
  CONSTRAINT `chk_dealer_credit_limit` CHECK ((`credit_limit` >= 0)),
  CONSTRAINT `chk_dealer_discount` CHECK ((`default_discount_pct` between 0 and 100)),
  CONSTRAINT `chk_dealer_payment_term` CHECK (((`payment_term_days` is null) or (`payment_term_days` between 1 and 365))),
  CONSTRAINT `chk_dealer_status` CHECK ((`status` in (_utf8mb4'PENDING_APPROVAL',_utf8mb4'ACTIVE',_utf8mb4'REJECTED',_utf8mb4'INACTIVE'))),
  CONSTRAINT `chk_dealer_tax_code` CHECK (((`tax_code` is null) or regexp_like(`tax_code`,_utf8mb4'^([0-9]{10}|[0-9]{13})$')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='B2B customer (optical shop or chain).';

-- ----- branch: Delivery point of a dealer with its own ordering account (GBR-SL-05).
--   Tham chiếu tới:
--     created_by -> user_account  [N : 1]
--     dealer_id -> dealer  [N : 1]
--     updated_by -> user_account  [N : 1, tuỳ chọn]
--     user_id -> user_account  [1 : 1]
--   Được tham chiếu bởi:
--     rx_order.branch_id,dealer_id  [1 : N]
CREATE TABLE `branch` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `dealer_id` bigint NOT NULL,
  `branch_code` varchar(10) NOT NULL,
  `name` varchar(150) NOT NULL,
  `address` varchar(255) NOT NULL,
  `receiver_name` varchar(100) NOT NULL,
  `phone` varchar(15) NOT NULL,
  `email` varchar(100) DEFAULT NULL,
  `user_id` bigint NOT NULL,
  `status` varchar(20) NOT NULL DEFAULT 'ACTIVE',
  `created_by` bigint NOT NULL,
  `updated_by` bigint DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `version` int NOT NULL DEFAULT '0' COMMENT 'optimistic lock (JPA @Version)',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_branch_dealer_code` (`dealer_id`,`branch_code`),
  UNIQUE KEY `uq_branch_user` (`user_id`),
  UNIQUE KEY `uq_branch_id_dealer` (`id`,`dealer_id`),
  KEY `fk_branch_created_by` (`created_by`),
  KEY `fk_branch_updated_by` (`updated_by`),
  CONSTRAINT `fk_branch_created_by` FOREIGN KEY (`created_by`) REFERENCES `user_account` (`id`),
  CONSTRAINT `fk_branch_dealer` FOREIGN KEY (`dealer_id`) REFERENCES `dealer` (`id`),
  CONSTRAINT `fk_branch_updated_by` FOREIGN KEY (`updated_by`) REFERENCES `user_account` (`id`),
  CONSTRAINT `fk_branch_user` FOREIGN KEY (`user_id`) REFERENCES `user_account` (`id`),
  CONSTRAINT `chk_branch_status` CHECK ((`status` in (_utf8mb4'ACTIVE',_utf8mb4'INACTIVE')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Delivery point of a dealer with its own ordering account (GBR-SL-05).';

-- ----- sales_assignment: History of the Sales in charge of a dealer; exactly one current row (DR-18).
--   Tham chiếu tới:
--     assigned_by -> user_account  [N : 1, tuỳ chọn]
--     dealer_id -> dealer  [N : 1]
--     sales_employee_id -> employee  [N : 1]
CREATE TABLE `sales_assignment` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `dealer_id` bigint NOT NULL,
  `sales_employee_id` bigint NOT NULL,
  `start_at` datetime NOT NULL,
  `end_at` datetime DEFAULT NULL COMMENT 'NULL = current',
  `reason` varchar(255) DEFAULT NULL,
  `assigned_by` bigint DEFAULT NULL,
  `current_flag` tinyint GENERATED ALWAYS AS ((case when (`end_at` is null) then 1 end)) STORED,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_sales_assignment_current` (`dealer_id`,`current_flag`),
  KEY `idx_sales_assignment_employee` (`sales_employee_id`,`end_at`),
  KEY `fk_sales_assignment_assigned_by` (`assigned_by`),
  CONSTRAINT `fk_sales_assignment_assigned_by` FOREIGN KEY (`assigned_by`) REFERENCES `user_account` (`id`),
  CONSTRAINT `fk_sales_assignment_dealer` FOREIGN KEY (`dealer_id`) REFERENCES `dealer` (`id`),
  CONSTRAINT `fk_sales_assignment_sales_employee` FOREIGN KEY (`sales_employee_id`) REFERENCES `employee` (`id`),
  CONSTRAINT `chk_sales_assignment_period` CHECK (((`end_at` is null) or (`end_at` >= `start_at`)))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='History of the Sales in charge of a dealer; exactly one current row (DR-18).';

-- ----- credit_request: Release an order held On Hold - Credit or raise a credit limit; decided by the Accountant or the Director (DR-21, UC-AC-07).
--   Tham chiếu tới:
--     dealer_id -> dealer  [N : 1]
--     decided_by -> user_account  [N : 1, tuỳ chọn]
--     requested_by -> user_account  [N : 1, tuỳ chọn]
--     rx_order_id -> rx_order  [N : 1, tuỳ chọn]
--   Được tham chiếu bởi:
--     attachment.credit_request_id  [1 : N]
CREATE TABLE `credit_request` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `request_code` varchar(20) NOT NULL COMMENT 'CR-YYMM-Seq (GBR-CM-28)',
  `dealer_id` bigint NOT NULL,
  `rx_order_id` bigint DEFAULT NULL,
  `request_type` varchar(20) NOT NULL,
  `proposed_limit` decimal(15,0) DEFAULT NULL,
  `approved_limit` decimal(15,0) DEFAULT NULL,
  `snap_credit_limit` decimal(15,0) NOT NULL,
  `snap_current_debt` decimal(15,0) NOT NULL,
  `snap_open_orders` decimal(15,0) NOT NULL DEFAULT '0',
  `snap_credit_used` decimal(15,0) NOT NULL,
  `snap_overdue_count` bigint NOT NULL DEFAULT '0',
  `snap_overdue_amount` decimal(15,0) NOT NULL DEFAULT '0',
  `reason` varchar(500) DEFAULT NULL,
  `status` varchar(20) NOT NULL DEFAULT 'PENDING',
  `requested_by` bigint DEFAULT NULL COMMENT 'NULL = created by the system on submission',
  `requested_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `decided_by` bigint DEFAULT NULL,
  `decided_at` datetime DEFAULT NULL,
  `decision_note` varchar(500) DEFAULT NULL,
  `pending_order_key` bigint GENERATED ALWAYS AS ((case when (`status` = _utf8mb4'PENDING') then `rx_order_id` end)) STORED,
  `pending_raise_key` bigint GENERATED ALWAYS AS ((case when ((`status` = _utf8mb4'PENDING') and (`request_type` = _utf8mb4'RAISE_LIMIT')) then `dealer_id` end)) STORED,
  `version` int NOT NULL DEFAULT '0' COMMENT 'optimistic lock (JPA @Version)',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_credit_request_code` (`request_code`),
  UNIQUE KEY `uq_credit_request_pending_order` (`pending_order_key`),
  UNIQUE KEY `uq_credit_request_pending_raise` (`pending_raise_key`),
  KEY `idx_credit_request_status` (`status`,`requested_at`),
  KEY `fk_credit_request_dealer` (`dealer_id`),
  KEY `fk_credit_request_rx_order` (`rx_order_id`),
  KEY `fk_credit_request_requested_by` (`requested_by`),
  KEY `fk_credit_request_decided_by` (`decided_by`),
  CONSTRAINT `fk_credit_request_dealer` FOREIGN KEY (`dealer_id`) REFERENCES `dealer` (`id`),
  CONSTRAINT `fk_credit_request_decided_by` FOREIGN KEY (`decided_by`) REFERENCES `user_account` (`id`),
  CONSTRAINT `fk_credit_request_requested_by` FOREIGN KEY (`requested_by`) REFERENCES `user_account` (`id`),
  CONSTRAINT `fk_credit_request_rx_order` FOREIGN KEY (`rx_order_id`) REFERENCES `rx_order` (`id`),
  CONSTRAINT `chk_credit_request_approved_limit` CHECK (((`approved_limit` is null) or ((`request_type` = _utf8mb4'RAISE_LIMIT') and (`approved_limit` >= 0)))),
  CONSTRAINT `chk_credit_request_code_format` CHECK (regexp_like(`request_code`,_utf8mb4'^CR-[0-9]{4}-[0-9]{3,}$')),
  CONSTRAINT `chk_credit_request_decision` CHECK (((`status` not in (_utf8mb4'APPROVED',_utf8mb4'REJECTED')) or ((`decided_by` is not null) and (`decided_at` is not null)))),
  CONSTRAINT `chk_credit_request_reject_note` CHECK (((`status` <> _utf8mb4'REJECTED') or (`decision_note` is not null))),
  CONSTRAINT `chk_credit_request_status` CHECK ((`status` in (_utf8mb4'PENDING',_utf8mb4'APPROVED',_utf8mb4'REJECTED',_utf8mb4'CLOSED'))),
  CONSTRAINT `chk_credit_request_target` CHECK ((((`request_type` = _utf8mb4'RELEASE_HELD_ORDER') and (`rx_order_id` is not null)) or ((`request_type` = _utf8mb4'RAISE_LIMIT') and (`rx_order_id` is null) and (`proposed_limit` is not null)))),
  CONSTRAINT `chk_credit_request_type` CHECK ((`request_type` in (_utf8mb4'RELEASE_HELD_ORDER',_utf8mb4'RAISE_LIMIT')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Release an order held On Hold - Credit or raise a credit limit; decided by the Accountant or the Director (DR-21, UC-AC-07).';

-- ----- approval_request: Director approval: new dealer terms, order discount above the maximum, preferential warranty remake price (DR-25).
--   Tham chiếu tới:
--     dealer_id -> dealer  [N : 1, tuỳ chọn]
--     decided_by -> user_account  [N : 1, tuỳ chọn]
--     requested_by -> user_account  [N : 1]
--     rx_order_id -> rx_order  [N : 1, tuỳ chọn]
--     warranty_request_id -> warranty_request  [N : 1, tuỳ chọn]
CREATE TABLE `approval_request` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `request_code` varchar(20) NOT NULL,
  `request_type` varchar(20) NOT NULL,
  `dealer_id` bigint DEFAULT NULL,
  `rx_order_id` bigint DEFAULT NULL,
  `warranty_request_id` bigint DEFAULT NULL,
  `requested_value` decimal(15,2) NOT NULL COMMENT 'discount % or price per eye',
  `permitted_value` decimal(15,2) DEFAULT NULL COMMENT 'permitted maximum at request time',
  `reason` varchar(500) NOT NULL,
  `status` varchar(20) NOT NULL DEFAULT 'PENDING',
  `requested_by` bigint NOT NULL,
  `requested_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `decided_by` bigint DEFAULT NULL,
  `decided_at` datetime DEFAULT NULL,
  `decision_note` varchar(500) DEFAULT NULL,
  `version` int NOT NULL DEFAULT '0' COMMENT 'optimistic lock (JPA @Version)',
  `current_discount_pct` decimal(5,2) DEFAULT NULL,
  `target_key` varchar(30) GENERATED ALWAYS AS ((case when (`status` = _utf8mb4'PENDING') then (case when (`dealer_id` is not null) then concat(_latin1'DEALER:',`dealer_id`) when (`rx_order_id` is not null) then concat(_latin1'ORDER:',`rx_order_id`) when (`warranty_request_id` is not null) then concat(_latin1'WARRANTY:',`warranty_request_id`) end) end)) STORED,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_approval_request_code` (`request_code`),
  UNIQUE KEY `uq_approval_request_pending` (`target_key`),
  KEY `idx_approval_request_status` (`status`,`requested_at`),
  KEY `fk_approval_request_dealer` (`dealer_id`),
  KEY `fk_approval_request_rx_order` (`rx_order_id`),
  KEY `fk_approval_request_warranty_request` (`warranty_request_id`),
  KEY `fk_approval_request_requested_by` (`requested_by`),
  KEY `fk_approval_request_decided_by` (`decided_by`),
  CONSTRAINT `fk_approval_request_dealer` FOREIGN KEY (`dealer_id`) REFERENCES `dealer` (`id`),
  CONSTRAINT `fk_approval_request_decided_by` FOREIGN KEY (`decided_by`) REFERENCES `user_account` (`id`),
  CONSTRAINT `fk_approval_request_requested_by` FOREIGN KEY (`requested_by`) REFERENCES `user_account` (`id`),
  CONSTRAINT `fk_approval_request_rx_order` FOREIGN KEY (`rx_order_id`) REFERENCES `rx_order` (`id`),
  CONSTRAINT `fk_approval_request_warranty_request` FOREIGN KEY (`warranty_request_id`) REFERENCES `warranty_request` (`id`),
  CONSTRAINT `chk_approval_request_code_format` CHECK (regexp_like(`request_code`,_utf8mb4'^AP-[0-9]{4}-[0-9]{3,}$')),
  CONSTRAINT `chk_approval_request_decision` CHECK (((`status` not in (_utf8mb4'APPROVED',_utf8mb4'REJECTED')) or ((`decided_by` is not null) and (`decided_at` is not null)))),
  CONSTRAINT `chk_approval_request_discount_snapshot` CHECK (((`request_type` <> _latin1'DEALER_DISCOUNT') or ((`current_discount_pct` between 0 and 100) and (`current_discount_pct` is not null)))),
  CONSTRAINT `chk_approval_request_reject_note` CHECK (((`status` <> _utf8mb4'REJECTED') or (`decision_note` is not null))),
  CONSTRAINT `chk_approval_request_status` CHECK ((`status` in (_utf8mb4'PENDING',_utf8mb4'APPROVED',_utf8mb4'REJECTED',_utf8mb4'CLOSED'))),
  CONSTRAINT `chk_approval_request_target` CHECK ((((`request_type` in (_latin1'NEW_DEALER_TERMS',_latin1'DEALER_DISCOUNT')) and (`dealer_id` is not null) and (`rx_order_id` is null) and (`warranty_request_id` is null)) or ((`request_type` = _latin1'ORDER_DISCOUNT') and (`rx_order_id` is not null) and (`dealer_id` is null) and (`warranty_request_id` is null)) or ((`request_type` = _latin1'WARRANTY_PRICE') and (`warranty_request_id` is not null) and (`dealer_id` is null) and (`rx_order_id` is null)))),
  CONSTRAINT `chk_approval_request_type` CHECK ((`request_type` in (_latin1'NEW_DEALER_TERMS',_latin1'DEALER_DISCOUNT',_latin1'ORDER_DISCOUNT',_latin1'WARRANTY_PRICE')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Director approval: new dealer terms, order discount above the maximum, preferential warranty remake price (DR-25).';

-- =====================================================================================
-- C. DANH MỤC TRÒNG, PHÔI & DỊCH VỤ
-- =====================================================================================

-- ----- brand: Lens and blank brand (lookup).
--   Được tham chiếu bởi:
--     blank.brand_id  [1 : N]
--     lens_product.brand_id  [1 : N]
CREATE TABLE `brand` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `name` varchar(100) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_brand_name` (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Lens and blank brand (lookup).';

-- ----- lens_design: Lens design, e.g. Smart Thin (lookup).
--   Được tham chiếu bởi:
--     lens_product.lens_design_id  [1 : N]
--     technical_limit.lens_design_id  [1 : N]
CREATE TABLE `lens_design` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `name` varchar(100) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_lens_design_name` (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Lens design, e.g. Smart Thin (lookup).';

-- ----- vision_zone: Vision zone / visual priority (lookup).
--   Được tham chiếu bởi:
--     lens_product.vision_zone_id  [1 : N]
CREATE TABLE `vision_zone` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `name` varchar(100) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_vision_zone_name` (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Vision zone / visual priority (lookup).';

-- ----- lens_material: Lens material (lookup).
--   Được tham chiếu bởi:
--     blank.lens_material_id  [1 : N]
--     lens_product.lens_material_id  [1 : N]
CREATE TABLE `lens_material` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `name` varchar(100) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_lens_material_name` (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Lens material (lookup).';

-- ----- lens_color: Lens colour (lookup).
--   Được tham chiếu bởi:
--     lens_product.lens_color_id  [1 : N]
CREATE TABLE `lens_color` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `name` varchar(100) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_lens_color_name` (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Lens colour (lookup).';

-- ----- color_feature: Photochromic / polarised feature (lookup).
--   Được tham chiếu bởi:
--     lens_product.color_feature_id  [1 : N]
CREATE TABLE `color_feature` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `name` varchar(100) NOT NULL,
  `is_photochromic` tinyint(1) NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_color_feature_name` (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Photochromic / polarised feature (lookup).';

-- ----- lens_type: SV / BF / PAL (lookup).
--   Được tham chiếu bởi:
--     lens_product.lens_type_id  [1 : N]
--     service_rule.lens_type_id  [1 : N]
--     technical_limit.lens_type_id  [1 : N]
CREATE TABLE `lens_type` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `code` varchar(10) NOT NULL,
  `name` varchar(60) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_lens_type_code` (`code`),
  UNIQUE KEY `uq_lens_type_name` (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='SV / BF / PAL (lookup).';

-- ----- refractive_index: Index with its commercial name, e.g. 1.60 MR-8 (lookup).
--   Được tham chiếu bởi:
--     blank.refractive_index_id  [1 : N]
--     lens_product.refractive_index_id  [1 : N]
--     technical_limit.refractive_index_id  [1 : N]
CREATE TABLE `refractive_index` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `name` varchar(30) NOT NULL,
  `index_value` decimal(3,2) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_refractive_index_name` (`name`),
  CONSTRAINT `chk_refractive_index_value` CHECK ((`index_value` between 1.40 and 2.00))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Index with its commercial name, e.g. 1.60 MR-8 (lookup).';

-- ----- coating: Coating of a lens product; has_ar_coat pre-selects stage 4 when the Lab Leader sets the order stages (GBR-LL-10).
--   Được tham chiếu bởi:
--     lens_product.coating_id  [1 : N]
CREATE TABLE `coating` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `name` varchar(100) NOT NULL,
  `has_ar_coat` tinyint(1) NOT NULL DEFAULT '1' COMMENT '0 = Coat One: stage 4 AR Coat not suggested',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_coating_name` (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Coating of a lens product; has_ar_coat pre-selects stage 4 when the Lab Leader sets the order stages (GBR-LL-10).';

-- ----- catalog_import: One imported version of the lens catalog (FILE-01) or the blank list and conversion table (FILE-05).
--   Tham chiếu tới:
--     imported_by -> user_account  [N : 1]
--   Được tham chiếu bởi:
--     blank.catalog_import_id  [1 : N]
--     lens_blank_conversion.catalog_import_id  [1 : N]
--     lens_product.catalog_import_id  [1 : N]
CREATE TABLE `catalog_import` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `import_type` varchar(10) NOT NULL,
  `version_no` int NOT NULL,
  `file_name` varchar(255) NOT NULL,
  `row_count` int NOT NULL DEFAULT '0',
  `rows_changed` int NOT NULL DEFAULT '0',
  `is_current` tinyint(1) NOT NULL DEFAULT '0',
  `imported_by` bigint NOT NULL,
  `imported_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `current_flag` tinyint GENERATED ALWAYS AS ((case when (`is_current` = 1) then 1 end)) STORED,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_catalog_import_version` (`import_type`,`version_no`),
  UNIQUE KEY `uq_catalog_import_current` (`import_type`,`current_flag`),
  KEY `fk_catalog_import_imported_by` (`imported_by`),
  CONSTRAINT `fk_catalog_import_imported_by` FOREIGN KEY (`imported_by`) REFERENCES `user_account` (`id`),
  CONSTRAINT `chk_catalog_import_rows` CHECK (((`row_count` >= 0) and (`rows_changed` >= 0))),
  CONSTRAINT `chk_catalog_import_type` CHECK ((`import_type` in (_utf8mb4'LENS',_utf8mb4'BLANK')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='One imported version of the lens catalog (FILE-01) or the blank list and conversion table (FILE-05).';

-- ----- lens_product: Finished RX lens (SKU) that dealers can order; current prices live here, NULL price = 'x'.
--   Tham chiếu tới:
--     brand_id -> brand  [N : 1]
--     catalog_import_id -> catalog_import  [N : 1, tuỳ chọn]
--     coating_id -> coating  [N : 1]
--     color_feature_id -> color_feature  [N : 1, tuỳ chọn]
--     created_by -> user_account  [N : 1, tuỳ chọn]
--     lens_color_id -> lens_color  [N : 1, tuỳ chọn]
--     lens_design_id -> lens_design  [N : 1]
--     lens_material_id -> lens_material  [N : 1]
--     lens_type_id -> lens_type  [N : 1]
--     refractive_index_id -> refractive_index  [N : 1]
--     updated_by -> user_account  [N : 1, tuỳ chọn]
--     vision_zone_id -> vision_zone  [N : 1]
--   Được tham chiếu bởi:
--     lens_blank_conversion.lens_product_id  [1 : N]
--     order_item.lens_product_id  [1 : N]
--     price_list_item.lens_product_id  [1 : N]
CREATE TABLE `lens_product` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `daisy_code` varchar(30) NOT NULL,
  `name_daisy` varchar(150) NOT NULL,
  `lw_code` varchar(20) DEFAULT NULL COMMENT 'LensWare code from the catalog column ''Ten ghep LW'' (LW code 1 + 2 + 3, e.g. PV5UWW); read through order_item.lens_product_id when the Lab Leader enters the order in LensWare (not copied to the order)',
  `brand_id` bigint NOT NULL,
  `lens_type_id` bigint NOT NULL,
  `lens_design_id` bigint NOT NULL,
  `vision_zone_id` bigint NOT NULL,
  `refractive_index_id` bigint NOT NULL,
  `lens_material_id` bigint NOT NULL,
  `coating_id` bigint NOT NULL,
  `lens_color_id` bigint DEFAULT NULL,
  `color_feature_id` bigint DEFAULT NULL,
  `retail_price_pair` decimal(15,0) DEFAULT NULL COMMENT 'VAT included',
  `retail_price_piece` decimal(15,0) DEFAULT NULL,
  `status` varchar(20) NOT NULL DEFAULT 'ACTIVE',
  `catalog_import_id` bigint DEFAULT NULL COMMENT 'NULL = manual UC-SA-11 entry; non-NULL = source FILE-01 import version.',
  `created_by` bigint DEFAULT NULL,
  `updated_by` bigint DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `version` int NOT NULL DEFAULT '0' COMMENT 'optimistic lock (JPA @Version)',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_lens_product_daisy_code` (`daisy_code`),
  KEY `fk_lens_product_brand` (`brand_id`),
  KEY `fk_lens_product_lens_type` (`lens_type_id`),
  KEY `fk_lens_product_lens_design` (`lens_design_id`),
  KEY `fk_lens_product_vision_zone` (`vision_zone_id`),
  KEY `fk_lens_product_refractive_index` (`refractive_index_id`),
  KEY `fk_lens_product_lens_material` (`lens_material_id`),
  KEY `fk_lens_product_coating` (`coating_id`),
  KEY `fk_lens_product_lens_color` (`lens_color_id`),
  KEY `fk_lens_product_color_feature` (`color_feature_id`),
  KEY `fk_lens_product_catalog_import` (`catalog_import_id`),
  KEY `fk_lens_product_created_by` (`created_by`),
  KEY `fk_lens_product_updated_by` (`updated_by`),
  CONSTRAINT `fk_lens_product_brand` FOREIGN KEY (`brand_id`) REFERENCES `brand` (`id`),
  CONSTRAINT `fk_lens_product_catalog_import` FOREIGN KEY (`catalog_import_id`) REFERENCES `catalog_import` (`id`),
  CONSTRAINT `fk_lens_product_coating` FOREIGN KEY (`coating_id`) REFERENCES `coating` (`id`),
  CONSTRAINT `fk_lens_product_color_feature` FOREIGN KEY (`color_feature_id`) REFERENCES `color_feature` (`id`),
  CONSTRAINT `fk_lens_product_created_by` FOREIGN KEY (`created_by`) REFERENCES `user_account` (`id`),
  CONSTRAINT `fk_lens_product_lens_color` FOREIGN KEY (`lens_color_id`) REFERENCES `lens_color` (`id`),
  CONSTRAINT `fk_lens_product_lens_design` FOREIGN KEY (`lens_design_id`) REFERENCES `lens_design` (`id`),
  CONSTRAINT `fk_lens_product_lens_material` FOREIGN KEY (`lens_material_id`) REFERENCES `lens_material` (`id`),
  CONSTRAINT `fk_lens_product_lens_type` FOREIGN KEY (`lens_type_id`) REFERENCES `lens_type` (`id`),
  CONSTRAINT `fk_lens_product_refractive_index` FOREIGN KEY (`refractive_index_id`) REFERENCES `refractive_index` (`id`),
  CONSTRAINT `fk_lens_product_updated_by` FOREIGN KEY (`updated_by`) REFERENCES `user_account` (`id`),
  CONSTRAINT `fk_lens_product_vision_zone` FOREIGN KEY (`vision_zone_id`) REFERENCES `vision_zone` (`id`),
  CONSTRAINT `chk_lens_product_price` CHECK ((((`retail_price_pair` is null) or (`retail_price_pair` > 0)) and ((`retail_price_piece` is null) or (`retail_price_piece` > 0)))),
  CONSTRAINT `chk_lens_product_status` CHECK ((`status` in (_utf8mb4'ACTIVE',_utf8mb4'HIDDEN',_utf8mb4'INACTIVE')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Finished RX lens (SKU) that dealers can order; current prices live here, NULL price = ''x''.';

-- ----- blank: Semi-finished blank of one import version (FILE-05, UC-SA-14).
--   Tham chiếu tới:
--     brand_id -> brand  [N : 1]
--     catalog_import_id -> catalog_import  [N : 1]
--     lens_material_id -> lens_material  [N : 1]
--     refractive_index_id -> refractive_index  [N : 1]
--   Được tham chiếu bởi:
--     job_lens.blank_id  [1 : N]
--     lens_blank_conversion.blank_id  [1 : N]
CREATE TABLE `blank` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `catalog_import_id` bigint NOT NULL,
  `blank_code` varchar(30) NOT NULL,
  `brand_id` bigint NOT NULL,
  `refractive_index_id` bigint NOT NULL,
  `lens_material_id` bigint NOT NULL,
  `base` decimal(4,2) DEFAULT NULL,
  `dia` smallint DEFAULT NULL,
  `add_power` decimal(4,2) DEFAULT NULL,
  `blank_type` varchar(10) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_blank_version_code` (`catalog_import_id`,`blank_code`),
  KEY `idx_blank_code` (`blank_code`),
  KEY `fk_blank_brand` (`brand_id`),
  KEY `fk_blank_refractive_index` (`refractive_index_id`),
  KEY `fk_blank_lens_material` (`lens_material_id`),
  CONSTRAINT `fk_blank_brand` FOREIGN KEY (`brand_id`) REFERENCES `brand` (`id`),
  CONSTRAINT `fk_blank_catalog_import` FOREIGN KEY (`catalog_import_id`) REFERENCES `catalog_import` (`id`),
  CONSTRAINT `fk_blank_lens_material` FOREIGN KEY (`lens_material_id`) REFERENCES `lens_material` (`id`),
  CONSTRAINT `fk_blank_refractive_index` FOREIGN KEY (`refractive_index_id`) REFERENCES `refractive_index` (`id`),
  CONSTRAINT `chk_blank_type` CHECK ((`blank_type` in (_utf8mb4'SV',_utf8mb4'FT',_utf8mb4'RT',_utf8mb4'PAL')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Semi-finished blank of one import version (FILE-05, UC-SA-14).';

-- ----- lens_blank_conversion: Blanks a finished lens can be made from, per import version (GBR-SA-01).
--   Tham chiếu tới:
--     blank_id -> blank  [N : 1]
--     catalog_import_id -> catalog_import  [N : 1]
--     lens_product_id -> lens_product  [N : 1]
CREATE TABLE `lens_blank_conversion` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `catalog_import_id` bigint NOT NULL,
  `lens_product_id` bigint NOT NULL,
  `blank_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_lens_blank_conversion` (`catalog_import_id`,`lens_product_id`,`blank_id`),
  KEY `idx_lbc_lens` (`lens_product_id`),
  KEY `idx_lbc_blank` (`blank_id`),
  CONSTRAINT `fk_lens_blank_conversion_blank` FOREIGN KEY (`blank_id`) REFERENCES `blank` (`id`),
  CONSTRAINT `fk_lens_blank_conversion_catalog_import` FOREIGN KEY (`catalog_import_id`) REFERENCES `catalog_import` (`id`),
  CONSTRAINT `fk_lens_blank_conversion_lens_product` FOREIGN KEY (`lens_product_id`) REFERENCES `lens_product` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Blanks a finished lens can be made from, per import version (GBR-SA-01).';

-- ----- technical_limit: Producible range per lens type x index (V.3.1); design set only for Smart Thin rows (V5, UC-SA-09).
--   Tham chiếu tới:
--     lens_design_id -> lens_design  [N : 1, tuỳ chọn]
--     lens_type_id -> lens_type  [N : 1]
--     refractive_index_id -> refractive_index  [N : 1]
--     updated_by -> user_account  [N : 1, tuỳ chọn]
CREATE TABLE `technical_limit` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `lens_type_id` bigint NOT NULL,
  `refractive_index_id` bigint NOT NULL,
  `lens_design_id` bigint DEFAULT NULL COMMENT 'NULL = all designs',
  `sph_min` decimal(5,2) NOT NULL,
  `sph_max` decimal(5,2) NOT NULL,
  `cyl_min` decimal(5,2) NOT NULL,
  `cyl_max` decimal(5,2) NOT NULL DEFAULT '0.00',
  `mcomp` decimal(5,2) NOT NULL COMMENT '|SPH| + |CYL| <= mcomp',
  `is_active` tinyint(1) NOT NULL DEFAULT '1',
  `design_key` bigint GENERATED ALWAYS AS (coalesce(`lens_design_id`,0)) STORED,
  `active_key` tinyint GENERATED ALWAYS AS ((case when (`is_active` = 1) then 1 end)) STORED,
  `updated_by` bigint DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `version` int NOT NULL DEFAULT '0' COMMENT 'optimistic lock (JPA @Version)',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_technical_limit_active` (`lens_type_id`,`refractive_index_id`,`design_key`,`active_key`),
  KEY `fk_technical_limit_refractive_index` (`refractive_index_id`),
  KEY `fk_technical_limit_lens_design` (`lens_design_id`),
  KEY `fk_technical_limit_updated_by` (`updated_by`),
  CONSTRAINT `fk_technical_limit_lens_design` FOREIGN KEY (`lens_design_id`) REFERENCES `lens_design` (`id`),
  CONSTRAINT `fk_technical_limit_lens_type` FOREIGN KEY (`lens_type_id`) REFERENCES `lens_type` (`id`),
  CONSTRAINT `fk_technical_limit_refractive_index` FOREIGN KEY (`refractive_index_id`) REFERENCES `refractive_index` (`id`),
  CONSTRAINT `fk_technical_limit_updated_by` FOREIGN KEY (`updated_by`) REFERENCES `user_account` (`id`),
  CONSTRAINT `chk_technical_limit_range` CHECK (((`sph_min` <= `sph_max`) and (`cyl_min` <= `cyl_max`) and (`mcomp` > 0)))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Producible range per lens type x index (V.3.1); design set only for Smart Thin rows (V5, UC-SA-09).';

-- ----- service_group: Group of additional services (lookup).
--   Được tham chiếu bởi:
--     additional_service.service_group_id  [1 : N]
CREATE TABLE `service_group` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `name` varchar(60) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_service_group_name` (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Group of additional services (lookup).';

-- ----- additional_service: Additional service with its current price (UC-SA-10).
--   Tham chiếu tới:
--     created_by -> user_account  [N : 1, tuỳ chọn]
--     service_group_id -> service_group  [N : 1]
--     updated_by -> user_account  [N : 1, tuỳ chọn]
--   Được tham chiếu bởi:
--     order_item_service.additional_service_id  [1 : N]
--     price_list_item.additional_service_id  [1 : N]
--     service_rule.additional_service_id  [1 : N]
CREATE TABLE `additional_service` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `service_code` char(6) NOT NULL,
  `name` varchar(150) NOT NULL,
  `service_group_id` bigint NOT NULL,
  `retail_price` decimal(15,0) NOT NULL,
  `price_unit` varchar(10) NOT NULL DEFAULT 'PAIR',
  `is_mandatory_over_limit` tinyint(1) NOT NULL DEFAULT '0',
  `is_mirror_coating` tinyint(1) NOT NULL DEFAULT '0',
  `tint_type` varchar(20) DEFAULT NULL,
  `note` varchar(255) DEFAULT NULL,
  `status` varchar(20) NOT NULL DEFAULT 'ACTIVE',
  `mandatory_flag` tinyint GENERATED ALWAYS AS ((case when ((`is_mandatory_over_limit` = 1) and (`status` = _utf8mb4'ACTIVE')) then 1 end)) STORED,
  `created_by` bigint DEFAULT NULL,
  `updated_by` bigint DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `version` int NOT NULL DEFAULT '0' COMMENT 'optimistic lock (JPA @Version)',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_additional_service_code` (`service_code`),
  UNIQUE KEY `uq_additional_service_name` (`name`),
  UNIQUE KEY `uq_additional_service_mandatory` (`mandatory_flag`),
  KEY `fk_additional_service_service_group` (`service_group_id`),
  KEY `fk_additional_service_created_by` (`created_by`),
  KEY `fk_additional_service_updated_by` (`updated_by`),
  CONSTRAINT `fk_additional_service_created_by` FOREIGN KEY (`created_by`) REFERENCES `user_account` (`id`),
  CONSTRAINT `fk_additional_service_service_group` FOREIGN KEY (`service_group_id`) REFERENCES `service_group` (`id`),
  CONSTRAINT `fk_additional_service_updated_by` FOREIGN KEY (`updated_by`) REFERENCES `user_account` (`id`),
  CONSTRAINT `chk_additional_service_code` CHECK (regexp_like(`service_code`,_utf8mb4'^[0-9]{6}$')),
  CONSTRAINT `chk_additional_service_price` CHECK ((`retail_price` > 0)),
  CONSTRAINT `chk_additional_service_status` CHECK ((`status` in (_utf8mb4'ACTIVE',_utf8mb4'INACTIVE'))),
  CONSTRAINT `chk_additional_service_tint_type` CHECK ((`tint_type` in (_utf8mb4'SOLID',_utf8mb4'GRADIENT',_utf8mb4'SAMPLE',_utf8mb4'PHOTO'))),
  CONSTRAINT `chk_additional_service_unit` CHECK ((`price_unit` in (_utf8mb4'PAIR',_utf8mb4'PIECE',_utf8mb4'ORDER')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Additional service with its current price (UC-SA-10).';

-- ----- service_rule: Compatibility of a service; a service without rules fits all lenses (SC-08).
--   Tham chiếu tới:
--     additional_service_id -> additional_service  [N : 1]
--     lens_type_id -> lens_type  [N : 1, tuỳ chọn]
CREATE TABLE `service_rule` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `additional_service_id` bigint NOT NULL,
  `lens_type_id` bigint DEFAULT NULL COMMENT 'NULL = all lens types',
  `min_index_value` decimal(3,2) DEFAULT NULL,
  `photochromic_allowed` tinyint(1) NOT NULL DEFAULT '1',
  `tint_allowed` tinyint(1) NOT NULL DEFAULT '1',
  `photochromic_required` tinyint(1) NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  KEY `fk_service_rule_additional_service` (`additional_service_id`),
  KEY `fk_service_rule_lens_type` (`lens_type_id`),
  CONSTRAINT `fk_service_rule_additional_service` FOREIGN KEY (`additional_service_id`) REFERENCES `additional_service` (`id`),
  CONSTRAINT `fk_service_rule_lens_type` FOREIGN KEY (`lens_type_id`) REFERENCES `lens_type` (`id`),
  CONSTRAINT `chk_service_rule_photochromic` CHECK (((`photochromic_required` = 0) or (`photochromic_allowed` = 1)))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Compatibility of a service; a service without rules fits all lenses (SC-08).';

-- ----- price_list: Price list version; publishing copies its prices to lens_product / additional_service (UC-SA-07, UC-SA-08).
--   Tham chiếu tới:
--     created_by -> user_account  [N : 1]
--     published_by -> user_account  [N : 1, tuỳ chọn]
--   Được tham chiếu bởi:
--     price_list_item.price_list_id  [1 : N]
CREATE TABLE `price_list` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `version_code` varchar(20) NOT NULL,
  `effective_from` date DEFAULT NULL,
  `status` varchar(20) NOT NULL DEFAULT 'DRAFT',
  `published_by` bigint DEFAULT NULL,
  `published_at` datetime DEFAULT NULL,
  `created_by` bigint NOT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `version` int NOT NULL DEFAULT '0' COMMENT 'optimistic lock (JPA @Version)',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_price_list_version` (`version_code`),
  KEY `fk_price_list_published_by` (`published_by`),
  KEY `fk_price_list_created_by` (`created_by`),
  CONSTRAINT `fk_price_list_created_by` FOREIGN KEY (`created_by`) REFERENCES `user_account` (`id`),
  CONSTRAINT `fk_price_list_published_by` FOREIGN KEY (`published_by`) REFERENCES `user_account` (`id`),
  CONSTRAINT `chk_price_list_published` CHECK (((`status` = _utf8mb4'DRAFT') or ((`published_by` is not null) and (`published_at` is not null)))),
  CONSTRAINT `chk_price_list_status` CHECK ((`status` in (_utf8mb4'DRAFT',_utf8mb4'PUBLISHED',_utf8mb4'ARCHIVED')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Price list version; publishing copies its prices to lens_product / additional_service (UC-SA-07, UC-SA-08).';

-- ----- price_list_item: Price of one lens product or one service in a version.
--   Tham chiếu tới:
--     additional_service_id -> additional_service  [N : 1, tuỳ chọn]
--     lens_product_id -> lens_product  [N : 1, tuỳ chọn]
--     price_list_id -> price_list  [N : 1]
CREATE TABLE `price_list_item` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `price_list_id` bigint NOT NULL,
  `lens_product_id` bigint DEFAULT NULL,
  `additional_service_id` bigint DEFAULT NULL,
  `retail_price_pair` decimal(15,0) DEFAULT NULL,
  `retail_price_piece` decimal(15,0) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_price_list_item_lens` (`price_list_id`,`lens_product_id`),
  UNIQUE KEY `uq_price_list_item_service` (`price_list_id`,`additional_service_id`),
  KEY `fk_price_list_item_lens_product` (`lens_product_id`),
  KEY `fk_price_list_item_additional_service` (`additional_service_id`),
  CONSTRAINT `fk_price_list_item_additional_service` FOREIGN KEY (`additional_service_id`) REFERENCES `additional_service` (`id`),
  CONSTRAINT `fk_price_list_item_lens_product` FOREIGN KEY (`lens_product_id`) REFERENCES `lens_product` (`id`),
  CONSTRAINT `fk_price_list_item_price_list` FOREIGN KEY (`price_list_id`) REFERENCES `price_list` (`id`),
  CONSTRAINT `chk_price_list_item_target` CHECK (((`lens_product_id` is null) <> (`additional_service_id` is null)))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Price of one lens product or one service in a version.';

-- =====================================================================================
-- D. ĐƠN RX & GIAO HÀNG
-- =====================================================================================

-- ----- order_status: The 13 order statuses of Table 2.7 (Rejected merged into Returned).
--   Được tham chiếu bởi:
--     order_status_history.from_status_id  [1 : N]
--     order_status_history.to_status_id  [1 : N]
--     rx_order.order_status_id  [1 : N]
CREATE TABLE `order_status` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `code` varchar(30) NOT NULL,
  `name` varchar(60) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_order_status_code` (`code`),
  UNIQUE KEY `uq_order_status_name` (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='The 13 order statuses of Table 2.7 (Rejected merged into Returned).';

-- ----- rx_order: RX order of a dealer or branch, placed by the dealer, the branch or the Sales.
--   Tham chiếu tới:
--     branch_id,dealer_id -> branch  [N : 1, tuỳ chọn]
--     created_by -> user_account  [N : 1]
--     dealer_id -> dealer  [N : 1]
--     order_status_id -> order_status  [N : 1]
--     sales_employee_id -> employee  [N : 1, tuỳ chọn]
--     warranty_request_id -> warranty_request  [N : 1, tuỳ chọn]
--   Được tham chiếu bởi:
--     approval_request.rx_order_id  [1 : N]
--     attachment.rx_order_id  [1 : N]
--     cannot_produce_report.rx_order_id  [1 : N]
--     credit_request.rx_order_id  [1 : N]
--     order_item.rx_order_id  [1 : N]
--     order_status_history.rx_order_id  [1 : N]
--     payment_allocation.rx_order_id  [1 : N]
--     recall_request.rx_order_id  [1 : N]
--     rx_order_stage.rx_order_id  [1 : N]
--     warranty_ticket.rx_order_id  [1 : N]
CREATE TABLE `rx_order` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `order_code` varchar(70) DEFAULT NULL COMMENT 'NULL while Draft (GBR-CM-16)',
  `dealer_id` bigint NOT NULL,
  `branch_id` bigint DEFAULT NULL,
  `created_by` bigint NOT NULL COMMENT 'account that created the order (DR-02)',
  `order_source` varchar(10) NOT NULL,
  `sales_employee_id` bigint DEFAULT NULL COMMENT 'Sales in charge at submission (snapshot, DR-02)',
  `store_staff_name` varchar(100) DEFAULT NULL,
  `customer_name` varchar(100) DEFAULT NULL,
  `customer_phone` varchar(15) DEFAULT NULL,
  `contact_address` varchar(255) DEFAULT NULL COMMENT 'delivery or contact address written on the order; NULL = address of the branch or head office',
  `order_status_id` bigint NOT NULL,
  `hold_credit` tinyint(1) NOT NULL DEFAULT '0',
  `hold_discount` tinyint(1) NOT NULL DEFAULT '0',
  `hold_reason` varchar(500) DEFAULT NULL COMMENT 'reason for a discount above the maximum',
  `is_urgent` tinyint(1) NOT NULL DEFAULT '0',
  `warranty_request_id` bigint DEFAULT NULL COMMENT 'set on a ''-BH'' chargeable or free warranty order',
  `requested_date` date DEFAULT NULL,
  `expected_date` date DEFAULT NULL,
  `expected_blank_date` date DEFAULT NULL COMMENT 'Waiting Blank',
  `discount_input` varchar(10) NOT NULL DEFAULT 'PERCENT',
  `discount_pct` decimal(5,2) NOT NULL DEFAULT '0.00',
  `retail_total` decimal(15,0) NOT NULL DEFAULT '0' COMMENT 'snapshot at submission, VAT included (DR-06)',
  `discount_amount` decimal(15,0) NOT NULL DEFAULT '0',
  `total_amount` decimal(15,0) NOT NULL DEFAULT '0' COMMENT 'counted in dealer debt from the delivered date (GBR-AC-03)',
  `payment_term_days` smallint DEFAULT NULL COMMENT 'frozen at the first delivery (GBR-AC-06)',
  `over_limit_flag` tinyint(1) NOT NULL DEFAULT '0',
  `note` varchar(500) DEFAULT NULL,
  `submitted_at` datetime DEFAULT NULL,
  `delivered_date` datetime DEFAULT NULL COMMENT 'first On Delivering datetime: debt starts here; settlement FIFO orders delivered earliest first',
  `close_reason` varchar(255) DEFAULT NULL COMMENT 'reason of a Cancelled order; return reasons are in order_status_history',
  `is_deleted` tinyint(1) NOT NULL DEFAULT '0' COMMENT 'deleted draft',
  `setup_draft` text COMMENT 'JSON draft payload saved by Lab Leader',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `version` int NOT NULL DEFAULT '0' COMMENT 'optimistic lock (JPA @Version)',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_rx_order_code` (`order_code`),
  KEY `idx_rx_order_dealer_submitted` (`dealer_id`,`submitted_at`),
  KEY `idx_rx_order_status` (`order_status_id`,`submitted_at`),
  KEY `idx_rx_order_dealer_delivered` (`dealer_id`,`delivered_date`),
  KEY `idx_rx_order_sales` (`sales_employee_id`,`submitted_at`),
  KEY `fk_rx_order_branch` (`branch_id`,`dealer_id`),
  KEY `fk_rx_order_created_by` (`created_by`),
  KEY `idx_rx_order_warranty_request` (`warranty_request_id`),
  CONSTRAINT `fk_rx_order_branch` FOREIGN KEY (`branch_id`, `dealer_id`) REFERENCES `branch` (`id`, `dealer_id`),
  CONSTRAINT `fk_rx_order_created_by` FOREIGN KEY (`created_by`) REFERENCES `user_account` (`id`),
  CONSTRAINT `fk_rx_order_dealer` FOREIGN KEY (`dealer_id`) REFERENCES `dealer` (`id`),
  CONSTRAINT `fk_rx_order_order_status` FOREIGN KEY (`order_status_id`) REFERENCES `order_status` (`id`),
  CONSTRAINT `fk_rx_order_sales_employee` FOREIGN KEY (`sales_employee_id`) REFERENCES `employee` (`id`),
  CONSTRAINT `fk_rx_order_warranty_request` FOREIGN KEY (`warranty_request_id`) REFERENCES `warranty_request` (`id`),
  CONSTRAINT `chk_rx_order_amounts` CHECK (((`retail_total` >= 0) and (`total_amount` >= 0) and (`total_amount` <= `retail_total`) and (`discount_amount` = (`retail_total` - `total_amount`)))),
  CONSTRAINT `chk_rx_order_code_submitted` CHECK (((`order_code` is null) = (`submitted_at` is null))),
  CONSTRAINT `chk_rx_order_discount` CHECK ((`discount_pct` between 0 and 100)),
  CONSTRAINT `chk_rx_order_discount_input` CHECK ((`discount_input` in (_utf8mb4'PERCENT',_utf8mb4'AMOUNT'))),
  CONSTRAINT `chk_rx_order_hold_discount` CHECK (((`hold_discount` = 0) or (`hold_reason` is not null))),
  CONSTRAINT `chk_rx_order_payment_term` CHECK (((`payment_term_days` is null) or (`payment_term_days` between 1 and 365))),
  CONSTRAINT `chk_rx_order_source` CHECK ((`order_source` in (_utf8mb4'DEALER',_utf8mb4'BRANCH',_utf8mb4'SALES')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='RX order of a dealer or branch, placed by the dealer, the branch or the Sales.';

-- ----- order_status_history: Every status change of an order (DR-11).
--   Tham chiếu tới:
--     changed_by -> user_account  [N : 1, tuỳ chọn]
--     from_status_id -> order_status  [N : 1, tuỳ chọn]
--     rx_order_id -> rx_order  [N : 1]
--     to_status_id -> order_status  [N : 1]
CREATE TABLE `order_status_history` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `rx_order_id` bigint NOT NULL,
  `from_status_id` bigint DEFAULT NULL,
  `to_status_id` bigint NOT NULL,
  `changed_by` bigint DEFAULT NULL COMMENT 'NULL = system',
  `changed_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `reason` varchar(500) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_order_status_history_order` (`rx_order_id`,`changed_at`),
  KEY `fk_order_status_history_from_status` (`from_status_id`),
  KEY `fk_order_status_history_to_status` (`to_status_id`),
  KEY `fk_order_status_history_changed_by` (`changed_by`),
  CONSTRAINT `fk_order_status_history_changed_by` FOREIGN KEY (`changed_by`) REFERENCES `user_account` (`id`),
  CONSTRAINT `fk_order_status_history_from_status` FOREIGN KEY (`from_status_id`) REFERENCES `order_status` (`id`),
  CONSTRAINT `fk_order_status_history_rx_order` FOREIGN KEY (`rx_order_id`) REFERENCES `rx_order` (`id`),
  CONSTRAINT `fk_order_status_history_to_status` FOREIGN KEY (`to_status_id`) REFERENCES `order_status` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Every status change of an order (DR-11).';

-- ----- order_item: One lens line of an order (a pair or a single lens of one product).
--   Tham chiếu tới:
--     lens_product_id -> lens_product  [N : 1]
--     rx_order_id -> rx_order  [N : 1]
--   Được tham chiếu bởi:
--     cannot_produce_report.order_item_id  [1 : N]
--     delivery_item.order_item_id  [1 : N]
--     order_eye.order_item_id  [1 : N]
--     order_item_service.order_item_id  [1 : N]
--     production_job.order_item_id  [1 : N]
--     warranty_request.order_item_id  [1 : N]
CREATE TABLE `order_item` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `rx_order_id` bigint NOT NULL,
  `line_no` smallint NOT NULL,
  `lens_product_id` bigint NOT NULL,
  `pair_type` varchar(10) NOT NULL DEFAULT 'PAIR',
  `quantity` smallint NOT NULL DEFAULT '1',
  `unit_price` decimal(15,0) NOT NULL DEFAULT '0' COMMENT 'snapshot (DR-06)',
  `line_total` decimal(15,0) NOT NULL DEFAULT '0',
  `corridor_mm` tinyint DEFAULT NULL,
  `tint_type` varchar(20) DEFAULT NULL,
  `tint_color` varchar(50) DEFAULT NULL,
  `tint_density` tinyint DEFAULT NULL COMMENT '%',
  `mirror_color` varchar(50) DEFAULT NULL COMMENT 'colour of the mirror coating when the service "Phủ tráng gương" is ordered',
  `frame_type` varchar(20) DEFAULT NULL,
  `frame_shape` varchar(50) DEFAULT NULL,
  `frame_a` decimal(4,1) DEFAULT NULL,
  `frame_b` decimal(4,1) DEFAULT NULL,
  `frame_c` decimal(4,1) DEFAULT NULL COMMENT 'bridge',
  `frame_d` decimal(4,1) DEFAULT NULL COMMENT 'max diagonal',
  `bvd` decimal(4,1) DEFAULT NULL,
  `pantoscopic_tilt` decimal(4,1) DEFAULT NULL,
  `z_tilt` decimal(4,1) DEFAULT NULL,
  `note` varchar(255) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_order_item_line` (`rx_order_id`,`line_no`),
  KEY `fk_order_item_lens_product` (`lens_product_id`),
  CONSTRAINT `fk_order_item_lens_product` FOREIGN KEY (`lens_product_id`) REFERENCES `lens_product` (`id`),
  CONSTRAINT `fk_order_item_rx_order` FOREIGN KEY (`rx_order_id`) REFERENCES `rx_order` (`id`),
  CONSTRAINT `chk_order_item_frame` CHECK (((`frame_type` is null) or (`frame_type` in (_utf8mb4'FULL_RIM',_utf8mb4'DRILLED',_utf8mb4'NYLON',_utf8mb4'SPORT')))),
  CONSTRAINT `chk_order_item_pair_type` CHECK ((`pair_type` in (_utf8mb4'PAIR',_utf8mb4'SINGLE'))),
  CONSTRAINT `chk_order_item_price` CHECK (((`unit_price` >= 0) and (`line_total` >= 0))),
  CONSTRAINT `chk_order_item_quantity` CHECK ((`quantity` > 0)),
  CONSTRAINT `chk_order_item_tint` CHECK (((`tint_type` is null) or (`tint_type` in (_utf8mb4'SOLID',_utf8mb4'GRADIENT',_utf8mb4'SAMPLE',_utf8mb4'PHOTO')))),
  CONSTRAINT `chk_order_item_tint_density` CHECK (((`tint_density` is null) or (`tint_density` between 0 and 100)))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='One lens line of an order (a pair or a single lens of one product).';

-- ----- order_eye: Prescription of one eye (R or L) of an order item; OD/OS never used (DR-04, DR-05).
--   Tham chiếu tới:
--     order_item_id -> order_item  [N : 1]
--   Được tham chiếu bởi:
--     job_lens.order_eye_id  [1 : N]
CREATE TABLE `order_eye` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `order_item_id` bigint NOT NULL,
  `side` char(1) NOT NULL,
  `sph` decimal(5,2) NOT NULL DEFAULT '0.00',
  `cyl` decimal(5,2) NOT NULL DEFAULT '0.00',
  `axis` smallint DEFAULT NULL,
  `add_power` decimal(4,2) DEFAULT NULL,
  `pd_far` decimal(4,1) DEFAULT NULL,
  `pd_near` decimal(4,1) DEFAULT NULL,
  `decentration` decimal(4,1) DEFAULT NULL,
  `fitting_height` decimal(4,1) DEFAULT NULL,
  `prism` decimal(4,2) DEFAULT NULL,
  `prism_base_in` decimal(4,2) DEFAULT NULL COMMENT 'prism dioptres base In (B.I)',
  `prism_base_out` decimal(4,2) DEFAULT NULL COMMENT 'prism dioptres base Out (B.O)',
  `prism_base_up` decimal(4,2) DEFAULT NULL COMMENT 'prism dioptres base Up (B.U)',
  `prism_base_down` decimal(4,2) DEFAULT NULL COMMENT 'prism dioptres base Down (B.D)',
  `base` decimal(4,2) DEFAULT NULL,
  `dia` smallint DEFAULT NULL,
  `over_limit` tinyint(1) NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_order_eye_item_side` (`order_item_id`,`side`),
  CONSTRAINT `fk_order_eye_order_item` FOREIGN KEY (`order_item_id`) REFERENCES `order_item` (`id`),
  CONSTRAINT `chk_order_eye_add` CHECK (((`add_power` is null) or ((`add_power` >= 0) and (((`add_power` * 100) % 25) = 0)))),
  CONSTRAINT `chk_order_eye_axis` CHECK (((`axis` is null) or (`axis` between 0 and 180))),
  CONSTRAINT `chk_order_eye_axis_cyl` CHECK (((`cyl` <> 0) or (`axis` is null))),
  CONSTRAINT `chk_order_eye_pd` CHECK ((((`pd_far` is null) or (((`pd_far` * 10) % 5) = 0)) and ((`pd_near` is null) or (((`pd_near` * 10) % 5) = 0)))),
  CONSTRAINT `chk_order_eye_prism` CHECK ((((`prism` is null) = ((`prism_base_in` is null) and (`prism_base_out` is null) and (`prism_base_up` is null) and (`prism_base_down` is null))) and ((`prism` is null) or ((`prism` > 0) and (`prism` <= 20))) and ((`prism_base_in` is null) or ((`prism_base_in` > 0) and (`prism_base_in` <= 20))) and ((`prism_base_out` is null) or ((`prism_base_out` > 0) and (`prism_base_out` <= 20))) and ((`prism_base_up` is null) or ((`prism_base_up` > 0) and (`prism_base_up` <= 20))) and ((`prism_base_down` is null) or ((`prism_base_down` > 0) and (`prism_base_down` <= 20))) and ((`prism_base_in` is null) or (`prism_base_out` is null)) and ((`prism_base_up` is null) or (`prism_base_down` is null)))),
  CONSTRAINT `chk_order_eye_side` CHECK ((`side` in (_utf8mb4'R',_utf8mb4'L'))),
  CONSTRAINT `chk_order_eye_step` CHECK (((((`sph` * 100) % 25) = 0) and (((`cyl` * 100) % 25) = 0)))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Prescription of one eye (R or L) of an order item; OD/OS never used (DR-04, DR-05).';

-- ----- order_item_service: Additional service added to an order item with its price snapshot (DR-06).
--   Bảng nối N : N giữa additional_service và order_item
--   Tham chiếu tới:
--     additional_service_id -> additional_service  [N : 1]
--     order_item_id -> order_item  [N : 1]
CREATE TABLE `order_item_service` (
  `order_item_id` bigint NOT NULL,
  `additional_service_id` bigint NOT NULL,
  `quantity` smallint NOT NULL DEFAULT '1',
  `unit_price` decimal(15,0) NOT NULL,
  PRIMARY KEY (`order_item_id`,`additional_service_id`),
  KEY `fk_order_item_service_additional_service` (`additional_service_id`),
  CONSTRAINT `fk_order_item_service_additional_service` FOREIGN KEY (`additional_service_id`) REFERENCES `additional_service` (`id`),
  CONSTRAINT `fk_order_item_service_order_item` FOREIGN KEY (`order_item_id`) REFERENCES `order_item` (`id`),
  CONSTRAINT `chk_order_item_service_values` CHECK (((`quantity` > 0) and (`unit_price` >= 0)))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Additional service added to an order item with its price snapshot (DR-06).';

CREATE TABLE `rx_order_service` (
  `rx_order_id` bigint NOT NULL,
  `additional_service_id` bigint NOT NULL,
  `unit_price` decimal(15,0) NOT NULL,
  PRIMARY KEY (`rx_order_id`,`additional_service_id`),
  KEY `fk_rx_order_service_catalog` (`additional_service_id`),
  CONSTRAINT `fk_rx_order_service_catalog` FOREIGN KEY (`additional_service_id`) REFERENCES `additional_service` (`id`),
  CONSTRAINT `fk_rx_order_service_order` FOREIGN KEY (`rx_order_id`) REFERENCES `rx_order` (`id`),
  CONSTRAINT `chk_rx_order_service_price` CHECK ((`unit_price` >= 0))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Services charged once per order (price unit ORDER).';

-- ----- recall_request: Recall of an order before production, decided by CS/Lab (UC-DE-03, UC-CS-02).
--   Tham chiếu tới:
--     decided_by -> user_account  [N : 1, tuỳ chọn]
--     requested_by -> user_account  [N : 1]
--     rx_order_id -> rx_order  [N : 1]
CREATE TABLE `recall_request` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `rx_order_id` bigint NOT NULL,
  `reason` varchar(255) NOT NULL,
  `status` varchar(20) NOT NULL DEFAULT 'PENDING',
  `requested_by` bigint NOT NULL,
  `requested_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `decided_by` bigint DEFAULT NULL,
  `decided_at` datetime DEFAULT NULL,
  `decision_note` varchar(255) DEFAULT NULL,
  `pending_key` bigint GENERATED ALWAYS AS ((case when (`status` = _utf8mb4'PENDING') then `rx_order_id` end)) STORED,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_recall_request_pending` (`pending_key`),
  KEY `fk_recall_request_rx_order` (`rx_order_id`),
  KEY `fk_recall_request_requested_by` (`requested_by`),
  KEY `fk_recall_request_decided_by` (`decided_by`),
  CONSTRAINT `fk_recall_request_decided_by` FOREIGN KEY (`decided_by`) REFERENCES `user_account` (`id`),
  CONSTRAINT `fk_recall_request_requested_by` FOREIGN KEY (`requested_by`) REFERENCES `user_account` (`id`),
  CONSTRAINT `fk_recall_request_rx_order` FOREIGN KEY (`rx_order_id`) REFERENCES `rx_order` (`id`),
  CONSTRAINT `chk_recall_request_decision` CHECK (((`status` = _utf8mb4'PENDING') or ((`decided_by` is not null) and (`decided_at` is not null)))),
  CONSTRAINT `chk_recall_request_status` CHECK ((`status` in (_utf8mb4'PENDING',_utf8mb4'APPROVED',_utf8mb4'DECLINED')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Recall of an order before production, decided by CS/Lab (UC-DE-03, UC-CS-02).';

-- ----- reason_category: Standard reasons why an order cannot be produced (UC-LL-03).
--   Được tham chiếu bởi:
--     cannot_produce_report.reason_category_id  [1 : N]
CREATE TABLE `reason_category` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `name` varchar(100) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_reason_category_name` (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Standard reasons why an order cannot be produced (UC-LL-03).';

-- ----- cannot_produce_report: Lab Leader's report that an order or item cannot be produced; CS/Lab then rejects the order (UC-LL-03, UC-CS-12).
--   Tham chiếu tới:
--     created_by -> user_account  [N : 1]
--     order_item_id -> order_item  [N : 1, tuỳ chọn]
--     reason_category_id -> reason_category  [N : 1]
--     rx_order_id -> rx_order  [N : 1]
CREATE TABLE `cannot_produce_report` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `rx_order_id` bigint NOT NULL,
  `order_item_id` bigint DEFAULT NULL,
  `reason_category_id` bigint NOT NULL,
  `explanation` varchar(500) NOT NULL,
  `suggestion` varchar(500) DEFAULT NULL,
  `created_by` bigint NOT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `fk_cannot_produce_report_rx_order` (`rx_order_id`),
  KEY `fk_cannot_produce_report_order_item` (`order_item_id`),
  KEY `fk_cannot_produce_report_reason_category` (`reason_category_id`),
  KEY `fk_cannot_produce_report_created_by` (`created_by`),
  CONSTRAINT `fk_cannot_produce_report_created_by` FOREIGN KEY (`created_by`) REFERENCES `user_account` (`id`),
  CONSTRAINT `fk_cannot_produce_report_order_item` FOREIGN KEY (`order_item_id`) REFERENCES `order_item` (`id`),
  CONSTRAINT `fk_cannot_produce_report_reason_category` FOREIGN KEY (`reason_category_id`) REFERENCES `reason_category` (`id`),
  CONSTRAINT `fk_cannot_produce_report_rx_order` FOREIGN KEY (`rx_order_id`) REFERENCES `rx_order` (`id`),
  CONSTRAINT `chk_cannot_produce_explanation` CHECK ((char_length(`explanation`) >= 20))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Lab Leader''s report that an order or item cannot be produced; CS/Lab then rejects the order (UC-LL-03, UC-CS-12).';

-- ----- delivery: One shipment of complete pairs (DR-13, DR-14, UC-CS-03, UC-CS-08).
--   Tham chiếu tới:
--     confirmed_by -> user_account  [N : 1, tuỳ chọn]
--     created_by -> user_account  [N : 1]
--   Được tham chiếu bởi:
--     attachment.delivery_id  [1 : N]
--     delivery_item.delivery_id  [1 : N]
CREATE TABLE `delivery` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `shipment_no` varchar(20) NOT NULL,
  `delivery_method` varchar(20) NOT NULL,
  `shipper_name` varchar(100) DEFAULT NULL,
  `waybill_no` varchar(50) DEFAULT NULL,
  `status` varchar(20) NOT NULL DEFAULT 'ON_DELIVERING',
  `created_by` bigint NOT NULL,
  `shipped_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `delivered_at` datetime DEFAULT NULL,
  `fail_reason` varchar(255) DEFAULT NULL,
  `confirmed_by` bigint DEFAULT NULL,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_delivery_shipment_no` (`shipment_no`),
  KEY `fk_delivery_created_by` (`created_by`),
  KEY `fk_delivery_confirmed_by` (`confirmed_by`),
  CONSTRAINT `fk_delivery_confirmed_by` FOREIGN KEY (`confirmed_by`) REFERENCES `user_account` (`id`),
  CONSTRAINT `fk_delivery_created_by` FOREIGN KEY (`created_by`) REFERENCES `user_account` (`id`),
  CONSTRAINT `chk_delivery_result` CHECK ((((`status` <> _utf8mb4'SUCCESS') or (`delivered_at` is not null)) and ((`status` <> _utf8mb4'FAILED') or (`fail_reason` is not null)))),
  CONSTRAINT `chk_delivery_shipment_format` CHECK (regexp_like(`shipment_no`,_utf8mb4'^SH-[0-9]{4}-[0-9]{3,}$')),
  CONSTRAINT `chk_delivery_status` CHECK ((`status` in (_utf8mb4'ON_DELIVERING',_utf8mb4'SUCCESS',_utf8mb4'FAILED')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='One shipment of complete pairs (DR-13, DR-14, UC-CS-03, UC-CS-08).';

-- ----- delivery_item: Pairs of an order item included in a shipment.
--   Bảng nối N : N giữa delivery và order_item
--   Tham chiếu tới:
--     delivery_id -> delivery  [N : 1]
--     order_item_id -> order_item  [N : 1]
CREATE TABLE `delivery_item` (
  `delivery_id` bigint NOT NULL,
  `order_item_id` bigint NOT NULL,
  `pair_qty` smallint NOT NULL DEFAULT '1',
  PRIMARY KEY (`delivery_id`,`order_item_id`),
  KEY `fk_delivery_item_order_item` (`order_item_id`),
  CONSTRAINT `fk_delivery_item_delivery` FOREIGN KEY (`delivery_id`) REFERENCES `delivery` (`id`),
  CONSTRAINT `fk_delivery_item_order_item` FOREIGN KEY (`order_item_id`) REFERENCES `order_item` (`id`),
  CONSTRAINT `chk_delivery_item_qty` CHECK ((`pair_qty` > 0))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Pairs of an order item included in a shipment.';

-- =====================================================================================
-- E. SẢN XUẤT & QC
-- =====================================================================================

-- ----- production_stage: The 5 production stages (A9); seeded, only steps and flags are edited (GBR-SA-07).
--   Được tham chiếu bởi:
--     coating_batch.stage_id  [1 : N]
--     defect_report.responsible_stage_id  [1 : N]
--     lab_disposition.return_stage_id  [1 : N]
--     production_step.stage_id  [1 : N]
--     rx_order_stage.stage_id  [1 : N]
--     stage_execution.stage_id  [1 : N]
CREATE TABLE `production_stage` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `stage_no` tinyint NOT NULL,
  `name` varchar(60) NOT NULL,
  `is_batch` tinyint(1) NOT NULL DEFAULT '0' COMMENT 'stages 3, 4: one worker starts and completes the batch (GBR-WK-01)',
  `is_active` tinyint(1) NOT NULL DEFAULT '1',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_production_stage_no` (`stage_no`),
  CONSTRAINT `chk_production_stage_no` CHECK ((`stage_no` between 1 and 5))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='The 5 production stages (A9); seeded, only steps and flags are edited (GBR-SA-07).';

-- ----- production_step: Steps of a stage with standard minutes (UC-SA-15).
--   Tham chiếu tới:
--     stage_id -> production_stage  [N : 1]
CREATE TABLE `production_step` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `stage_id` bigint NOT NULL,
  `seq` tinyint NOT NULL,
  `name` varchar(60) NOT NULL,
  `std_minutes` smallint DEFAULT NULL,
  `is_qc_step` tinyint(1) NOT NULL DEFAULT '0',
  `is_active` tinyint(1) NOT NULL DEFAULT '1',
  `version` int NOT NULL DEFAULT '0' COMMENT 'Optimistic lock for UC-SA-15',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_production_step_seq` (`stage_id`,`seq`),
  UNIQUE KEY `uq_production_step_name` (`stage_id`,`name`),
  CONSTRAINT `fk_production_step_stage` FOREIGN KEY (`stage_id`) REFERENCES `production_stage` (`id`),
  CONSTRAINT `chk_production_step_minutes` CHECK (((`std_minutes` is null) or (`std_minutes` between 1 and 600)))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Steps of a stage with standard minutes (UC-SA-15).';

-- ----- rx_order_stage: Stages set by the Lab Leader for an order after accepting it (UC-LL-01, GBR-LL-10); every JOB of the order follows them in stage_no order. Stages 1, 2, 3 and 5 are required, stage 4 AR Coat is optional (checked by the server).
--   Bảng nối N : N giữa production_stage và rx_order
--   Tham chiếu tới:
--     rx_order_id -> rx_order  [N : 1]
--     set_by -> user_account  [N : 1]
--     stage_id -> production_stage  [N : 1]
CREATE TABLE `rx_order_stage` (
  `rx_order_id` bigint NOT NULL,
  `stage_id` bigint NOT NULL,
  `set_by` bigint NOT NULL,
  `set_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`rx_order_id`,`stage_id`),
  KEY `fk_rx_order_stage_stage` (`stage_id`),
  KEY `fk_rx_order_stage_set_by` (`set_by`),
  CONSTRAINT `fk_rx_order_stage_rx_order` FOREIGN KEY (`rx_order_id`) REFERENCES `rx_order` (`id`),
  CONSTRAINT `fk_rx_order_stage_set_by` FOREIGN KEY (`set_by`) REFERENCES `user_account` (`id`),
  CONSTRAINT `fk_rx_order_stage_stage` FOREIGN KEY (`stage_id`) REFERENCES `production_stage` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Stages set by the Lab Leader for an order after accepting it (UC-LL-01, GBR-LL-10); every JOB of the order follows them in stage_no order. Stages 1, 2, 3 and 5 are required, stage 4 AR Coat is optional (checked by the server).';

-- ----- production_job: One production attempt of an order item under a LensWare JOB: original, remake or warranty remake.
--   Tham chiếu tới:
--     approved_by -> user_account  [N : 1]
--     order_item_id -> order_item  [N : 1]
--     parent_job_id -> production_job  [N : 1, tuỳ chọn]
--     warranty_request_id -> warranty_request  [1 : 1, tuỳ chọn]
--   Được tham chiếu bởi:
--     defect_report.production_job_id  [1 : N]
--     job_lens.production_job_id  [1 : N]
--     lab_disposition.remake_job_id  [1 : 1]
--     production_job.parent_job_id  [1 : N]
--     stage_execution.production_job_id  [1 : N]
CREATE TABLE `production_job` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `order_item_id` bigint NOT NULL,
  `job_no` varchar(20) NOT NULL COMMENT 'JOB number generated by LensWare from the LW code and the prescription; shared by both lenses of the order item',
  `attempt_no` tinyint NOT NULL DEFAULT '1',
  `attempt_type` varchar(20) NOT NULL DEFAULT 'ORIGINAL',
  `parent_job_id` bigint DEFAULT NULL COMMENT 'job this attempt remakes',
  `warranty_request_id` bigint DEFAULT NULL,
  `job_active` tinyint(1) NOT NULL DEFAULT '1',
  `status` varchar(20) NOT NULL DEFAULT 'ACTIVE',
  `approved_by` bigint NOT NULL,
  `approved_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `active_job_key` varchar(20) GENERATED ALWAYS AS ((case when (`job_active` = 1) then `job_no` end)) STORED,
  `version` int NOT NULL DEFAULT '0' COMMENT 'optimistic lock (JPA @Version)',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_production_job_attempt` (`order_item_id`,`attempt_no`),
  UNIQUE KEY `uq_production_job_active_no` (`active_job_key`),
  KEY `idx_production_job_warranty` (`warranty_request_id`),
  KEY `idx_production_job_no` (`job_no`),
  KEY `fk_production_job_parent_job` (`parent_job_id`),
  KEY `fk_production_job_approved_by` (`approved_by`),
  CONSTRAINT `fk_production_job_approved_by` FOREIGN KEY (`approved_by`) REFERENCES `user_account` (`id`),
  CONSTRAINT `fk_production_job_order_item` FOREIGN KEY (`order_item_id`) REFERENCES `order_item` (`id`),
  CONSTRAINT `fk_production_job_parent_job` FOREIGN KEY (`parent_job_id`) REFERENCES `production_job` (`id`),
  CONSTRAINT `fk_production_job_warranty_request` FOREIGN KEY (`warranty_request_id`) REFERENCES `warranty_request` (`id`),
  CONSTRAINT `chk_production_job_parent` CHECK (((`attempt_type` = _utf8mb4'ORIGINAL') or (`parent_job_id` is not null) or (`warranty_request_id` is not null))),
  CONSTRAINT `chk_production_job_status` CHECK ((`status` in (_utf8mb4'ACTIVE',_utf8mb4'COMPLETED',_utf8mb4'STOPPED'))),
  CONSTRAINT `chk_production_job_type` CHECK ((`attempt_type` in (_utf8mb4'ORIGINAL',_utf8mb4'REMAKE',_utf8mb4'WARRANTY_REMAKE'))),
  CONSTRAINT `chk_production_job_warranty` CHECK (((`attempt_type` <> _utf8mb4'WARRANTY_REMAKE') or (`warranty_request_id` is not null)))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='One production attempt of an order item under a LensWare JOB: original, remake or warranty remake.';

-- ----- job_lens: One lens (eye) produced in a job, with the blank used and its item status.
--   Tham chiếu tới:
--     blank_id -> blank  [N : 1]
--     order_eye_id -> order_eye  [N : 1]
--     production_job_id -> production_job  [N : 1]
--   Được tham chiếu bởi:
--     qc_inspection.job_lens_id  [1 : N]
CREATE TABLE `job_lens` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `production_job_id` bigint NOT NULL,
  `order_eye_id` bigint NOT NULL,
  `blank_id` bigint NOT NULL,
  `lens_status` varchar(20) NOT NULL DEFAULT 'IN_PRODUCTION',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_job_lens` (`production_job_id`,`order_eye_id`),
  KEY `fk_job_lens_order_eye` (`order_eye_id`),
  KEY `fk_job_lens_blank` (`blank_id`),
  CONSTRAINT `fk_job_lens_blank` FOREIGN KEY (`blank_id`) REFERENCES `blank` (`id`),
  CONSTRAINT `fk_job_lens_order_eye` FOREIGN KEY (`order_eye_id`) REFERENCES `order_eye` (`id`),
  CONSTRAINT `fk_job_lens_production_job` FOREIGN KEY (`production_job_id`) REFERENCES `production_job` (`id`),
  CONSTRAINT `chk_job_lens_status` CHECK ((`lens_status` in (_utf8mb4'IN_PRODUCTION',_utf8mb4'WAITING_QC1',_utf8mb4'PASS_1',_utf8mb4'FAIL_1',_utf8mb4'WAITING_QC2',_utf8mb4'PASS_2',_utf8mb4'FAIL_2',_utf8mb4'WAITING_DISPOSITION',_utf8mb4'REWORK',_utf8mb4'REMADE',_utf8mb4'CANCELLED',_utf8mb4'READY_TO_DELIVERY',_utf8mb4'DELIVERED')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='One lens (eye) produced in a job, with the blank used and its item status.';

-- ----- coating_batch: Group of jobs coated together at stage 3 or 4, started and completed by one worker (GBR-WK-01).
--   Tham chiếu tới:
--     stage_id -> production_stage  [N : 1]
--     worker_id -> employee  [N : 1]
--   Được tham chiếu bởi:
--     stage_execution.coating_batch_id  [1 : N]
CREATE TABLE `coating_batch` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `batch_code` varchar(20) NOT NULL,
  `stage_id` bigint NOT NULL,
  `worker_id` bigint NOT NULL,
  `started_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `completed_at` datetime DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_coating_batch_code` (`batch_code`),
  KEY `fk_coating_batch_stage` (`stage_id`),
  KEY `fk_coating_batch_worker` (`worker_id`),
  CONSTRAINT `fk_coating_batch_stage` FOREIGN KEY (`stage_id`) REFERENCES `production_stage` (`id`),
  CONSTRAINT `fk_coating_batch_worker` FOREIGN KEY (`worker_id`) REFERENCES `employee` (`id`),
  CONSTRAINT `chk_coating_batch_code_format` CHECK (regexp_like(`batch_code`,_utf8mb4'^(HC|AR)-[0-9]{6}-[0-9]{2,}$')),
  CONSTRAINT `chk_coating_batch_time` CHECK (((`completed_at` is null) or (`completed_at` >= `started_at`)))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Group of jobs coated together at stage 3 or 4, started and completed by one worker (GBR-WK-01).';

-- ----- stage_execution: One execution of a stage of a job by one worker (DR-11, Table 2.9); a rework is a new row.
--   Tham chiếu tới:
--     coating_batch_id -> coating_batch  [N : 1, tuỳ chọn]
--     production_job_id -> production_job  [N : 1]
--     stage_id -> production_stage  [N : 1]
--     worker_id -> employee  [N : 1, tuỳ chọn]
CREATE TABLE `stage_execution` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `production_job_id` bigint NOT NULL,
  `stage_id` bigint NOT NULL,
  `seq` tinyint NOT NULL,
  `eye` varchar(10) NOT NULL DEFAULT 'BOTH' COMMENT 'eye scope of this run: R, L or BOTH',
  `status` varchar(20) NOT NULL DEFAULT 'NOT_STARTED',
  `is_rework` tinyint(1) NOT NULL DEFAULT '0',
  `lab_disposition_id` bigint DEFAULT NULL COMMENT 'set on rows created by a REWORK decision',
  `worker_id` bigint DEFAULT NULL,
  `coating_batch_id` bigint DEFAULT NULL,
  `started_at` datetime DEFAULT NULL,
  `completed_at` datetime DEFAULT NULL,
  `ng_qty` tinyint NOT NULL DEFAULT '0',
  `stop_reason` varchar(255) DEFAULT NULL,
  `is_flagged` tinyint(1) NOT NULL DEFAULT '0' COMMENT 'finished faster than the ratio x standard time',
  `std_minutes_applied` smallint DEFAULT NULL COMMENT 'standard minutes in force at completion (active non-QC steps, SC-18); flag and time-vs-standard read it',
  PRIMARY KEY (`id`),
  KEY `idx_stage_execution_job` (`production_job_id`,`seq`),
  KEY `idx_stage_execution_worker` (`worker_id`,`completed_at`),
  KEY `idx_stage_execution_completed` (`completed_at`),
  KEY `fk_stage_execution_stage` (`stage_id`),
  KEY `fk_stage_execution_coating_batch` (`coating_batch_id`),
  KEY `idx_stage_execution_disposition` (`lab_disposition_id`),
  CONSTRAINT `fk_stage_execution_coating_batch` FOREIGN KEY (`coating_batch_id`) REFERENCES `coating_batch` (`id`),
  CONSTRAINT `fk_stage_execution_lab_disposition` FOREIGN KEY (`lab_disposition_id`) REFERENCES `lab_disposition` (`id`),
  CONSTRAINT `fk_stage_execution_production_job` FOREIGN KEY (`production_job_id`) REFERENCES `production_job` (`id`),
  CONSTRAINT `fk_stage_execution_stage` FOREIGN KEY (`stage_id`) REFERENCES `production_stage` (`id`),
  CONSTRAINT `fk_stage_execution_worker` FOREIGN KEY (`worker_id`) REFERENCES `employee` (`id`),
  CONSTRAINT `chk_stage_execution_eye` CHECK ((`eye` in (_utf8mb4'R',_utf8mb4'L',_utf8mb4'BOTH'))),
  CONSTRAINT `chk_stage_execution_finished` CHECK (((`status` <> _utf8mb4'FINISHED') or (`completed_at` is not null))),
  CONSTRAINT `chk_stage_execution_ng` CHECK ((`ng_qty` between 0 and 2)),
  CONSTRAINT `chk_stage_execution_started` CHECK (((`status` = _utf8mb4'NOT_STARTED') or ((`worker_id` is not null) and (`started_at` is not null)))),
  CONSTRAINT `chk_stage_execution_status` CHECK ((`status` in (_utf8mb4'NOT_STARTED',_utf8mb4'IN_PROCESS',_utf8mb4'FINISHED',_utf8mb4'STOPPED'))),
  CONSTRAINT `chk_stage_execution_time` CHECK (((`completed_at` is null) or (`completed_at` >= `started_at`)))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='One execution of a stage of a job by one worker (DR-11, Table 2.9); a rework is a new row.';

-- ----- qc_inspection: One QC1 or QC2 inspection of a lens (UC-QC-01, UC-QC-02); never overwritten.
--   Tham chiếu tới:
--     inspected_by -> employee  [N : 1]
--     job_lens_id -> job_lens  [N : 1]
--   Được tham chiếu bởi:
--     defect_report.qc_inspection_id  [1 : N]
CREATE TABLE `qc_inspection` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `job_lens_id` bigint NOT NULL,
  `checkpoint` char(3) NOT NULL,
  `result` varchar(10) NOT NULL,
  `measured_sph` decimal(5,2) DEFAULT NULL,
  `measured_cyl` decimal(5,2) DEFAULT NULL,
  `measured_axis` smallint DEFAULT NULL,
  `remarks` varchar(500) DEFAULT NULL,
  `inspected_by` bigint NOT NULL,
  `inspected_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_qc_inspection_inspector` (`inspected_by`,`inspected_at`),
  KEY `idx_qc_inspection_time` (`inspected_at`),
  KEY `fk_qc_inspection_job_lens` (`job_lens_id`),
  CONSTRAINT `fk_qc_inspection_inspected_by` FOREIGN KEY (`inspected_by`) REFERENCES `employee` (`id`),
  CONSTRAINT `fk_qc_inspection_job_lens` FOREIGN KEY (`job_lens_id`) REFERENCES `job_lens` (`id`),
  CONSTRAINT `chk_qc_inspection_checkpoint` CHECK ((`checkpoint` in (_utf8mb4'QC1',_utf8mb4'QC2'))),
  CONSTRAINT `chk_qc_inspection_result` CHECK ((`result` in (_utf8mb4'PASS',_utf8mb4'FAIL')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='One QC1 or QC2 inspection of a lens (UC-QC-01, UC-QC-02); never overwritten.';

-- ----- defect_group: The 8 defect groups of the factory's defect report (GBR-QC-11); seeded, only renamed.
--   Được tham chiếu bởi:
--     defect_code.defect_group_id  [1 : N]
--     warranty_request.defect_group_id  [1 : N]
CREATE TABLE `defect_group` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `code` varchar(10) NOT NULL,
  `name` varchar(100) NOT NULL,
  `is_active` tinyint(1) NOT NULL DEFAULT '1',
  `version` int NOT NULL DEFAULT '0' COMMENT 'Optimistic lock for UC-SA-16',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_defect_group_code` (`code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='The 8 defect groups of the factory''s defect report (GBR-QC-11); seeded, only renamed.';

-- ----- defect_code: Defect code within a group (UC-SA-16, GBR-SA-08); used codes are deactivated, never deleted.
--   Tham chiếu tới:
--     defect_group_id -> defect_group  [N : 1]
--     updated_by -> user_account  [N : 1, tuỳ chọn]
--   Được tham chiếu bởi:
--     defect_report.defect_code_id  [1 : N]
CREATE TABLE `defect_code` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `code` varchar(10) NOT NULL,
  `defect_group_id` bigint NOT NULL,
  `name` varchar(150) NOT NULL,
  `is_active` tinyint(1) NOT NULL DEFAULT '1',
  `updated_by` bigint DEFAULT NULL,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `version` int NOT NULL DEFAULT '0' COMMENT 'Optimistic lock for UC-SA-16',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_defect_code` (`code`),
  KEY `fk_defect_code_defect_group` (`defect_group_id`),
  KEY `fk_defect_code_updated_by` (`updated_by`),
  CONSTRAINT `fk_defect_code_defect_group` FOREIGN KEY (`defect_group_id`) REFERENCES `defect_group` (`id`),
  CONSTRAINT `fk_defect_code_updated_by` FOREIGN KEY (`updated_by`) REFERENCES `user_account` (`id`),
  CONSTRAINT `chk_defect_code_format` CHECK (regexp_like(`code`,_utf8mb4'^[A-Za-z0-9-]{1,10}$'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Defect code within a group (UC-SA-16, GBR-SA-08); used codes are deactivated, never deleted.';

-- ----- defect_report: Defect of one or both lenses of a JOB reported by QC or a worker, with the responsible stage and worker (UC-QC-02, UC-WK-03, GBR-QC-07).
--   Tham chiếu tới:
--     defect_code_id -> defect_code  [N : 1]
--     production_job_id -> production_job  [N : 1]
--     qc_inspection_id -> qc_inspection  [N : 1, tuỳ chọn]
--     reported_by -> employee  [N : 1]
--     responsible_stage_id -> production_stage  [N : 1]
--     responsible_worker_id -> employee  [N : 1, tuỳ chọn]
--   Được tham chiếu bởi:
--     attachment.defect_report_id  [1 : N]
--     lab_disposition.defect_report_id  [1 : 1]
CREATE TABLE `defect_report` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `production_job_id` bigint NOT NULL COMMENT 'the JOB (lens pair) the defect belongs to',
  `eye` varchar(4) NOT NULL COMMENT 'affected lens(es) of the JOB: R, L or BOTH',
  `qc_inspection_id` bigint DEFAULT NULL COMMENT 'QC FAIL inspection that raised the report (first lens when BOTH)',
  `source` varchar(10) NOT NULL,
  `qc_recommendation` varchar(10) DEFAULT NULL COMMENT 'QC preliminary recommendation Rework or Remake (UC-QC-02, GBR-QC-09); the Lab Leader decides in lab_disposition',
  `defect_code_id` bigint NOT NULL,
  `description` varchar(500) DEFAULT NULL,
  `responsible_stage_id` bigint NOT NULL,
  `responsible_worker_id` bigint DEFAULT NULL,
  `reported_by` bigint NOT NULL,
  `reported_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_defect_report_time` (`reported_at`),
  KEY `fk_defect_report_production_job` (`production_job_id`),
  KEY `fk_defect_report_qc_inspection` (`qc_inspection_id`),
  KEY `fk_defect_report_defect_code` (`defect_code_id`),
  KEY `fk_defect_report_responsible_stage` (`responsible_stage_id`),
  KEY `fk_defect_report_responsible_worker` (`responsible_worker_id`),
  KEY `fk_defect_report_reported_by` (`reported_by`),
  CONSTRAINT `fk_defect_report_defect_code` FOREIGN KEY (`defect_code_id`) REFERENCES `defect_code` (`id`),
  CONSTRAINT `fk_defect_report_production_job` FOREIGN KEY (`production_job_id`) REFERENCES `production_job` (`id`),
  CONSTRAINT `fk_defect_report_qc_inspection` FOREIGN KEY (`qc_inspection_id`) REFERENCES `qc_inspection` (`id`),
  CONSTRAINT `fk_defect_report_reported_by` FOREIGN KEY (`reported_by`) REFERENCES `employee` (`id`),
  CONSTRAINT `fk_defect_report_responsible_stage` FOREIGN KEY (`responsible_stage_id`) REFERENCES `production_stage` (`id`),
  CONSTRAINT `fk_defect_report_responsible_worker` FOREIGN KEY (`responsible_worker_id`) REFERENCES `employee` (`id`),
  CONSTRAINT `chk_defect_report_eye` CHECK ((`eye` in (_utf8mb4'R',_utf8mb4'L',_utf8mb4'BOTH'))),
  CONSTRAINT `chk_defect_report_qc` CHECK (((`source` <> _utf8mb4'QC') or (`qc_inspection_id` is not null))),
  CONSTRAINT `chk_defect_report_qc_recommendation` CHECK (((`source` <> _utf8mb4'QC') or (`qc_recommendation` is not null))),
  CONSTRAINT `chk_defect_report_recommendation` CHECK (((`qc_recommendation` is null) or (`qc_recommendation` in (_utf8mb4'REWORK',_utf8mb4'REMAKE')))),
  CONSTRAINT `chk_defect_report_source` CHECK ((`source` in (_utf8mb4'QC',_utf8mb4'WORKER')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Defect of one or both lenses of a JOB reported by QC or a worker, with the responsible stage and worker (UC-QC-02, UC-WK-03, GBR-QC-07).';

-- ----- lab_disposition: Lab Leader's decision on a defect report: Rework, Remake or Cancelled (Table 2.11, UC-LL-08).
--   Tham chiếu tới:
--     decided_by -> user_account  [N : 1]
--     defect_report_id -> defect_report  [1 : 1]
--     remake_job_id -> production_job  [1 : 1, tuỳ chọn]
--     return_stage_id -> production_stage  [N : 1, tuỳ chọn]
CREATE TABLE `lab_disposition` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `defect_report_id` bigint NOT NULL,
  `decision` varchar(10) NOT NULL,
  `eye` varchar(10) NOT NULL DEFAULT 'BOTH' COMMENT 'eye scope of the decision: R, L or BOTH',
  `return_stage_id` bigint DEFAULT NULL,
  `remake_job_id` bigint DEFAULT NULL,
  `reason` varchar(255) DEFAULT NULL,
  `dealer_confirmed_at` datetime DEFAULT NULL COMMENT 'CS/Lab confirmed the dealer accepts the new delivery date',
  `dealer_confirm_note` varchar(255) DEFAULT NULL,
  `decided_by` bigint NOT NULL,
  `decided_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_lab_disposition_report` (`defect_report_id`),
  UNIQUE KEY `uq_lab_disposition_remake_job` (`remake_job_id`),
  KEY `idx_lab_disposition_decided` (`decided_at`),
  KEY `fk_lab_disposition_return_stage` (`return_stage_id`),
  KEY `fk_lab_disposition_decided_by` (`decided_by`),
  CONSTRAINT `fk_lab_disposition_decided_by` FOREIGN KEY (`decided_by`) REFERENCES `user_account` (`id`),
  CONSTRAINT `fk_lab_disposition_defect_report` FOREIGN KEY (`defect_report_id`) REFERENCES `defect_report` (`id`),
  CONSTRAINT `fk_lab_disposition_remake_job` FOREIGN KEY (`remake_job_id`) REFERENCES `production_job` (`id`),
  CONSTRAINT `fk_lab_disposition_return_stage` FOREIGN KEY (`return_stage_id`) REFERENCES `production_stage` (`id`),
  CONSTRAINT `chk_lab_disposition_cancelled` CHECK (((`decision` <> _utf8mb4'CANCELLED') or (char_length(`reason`) >= 20))),
  CONSTRAINT `chk_lab_disposition_eye` CHECK ((`eye` in (_utf8mb4'R',_utf8mb4'L',_utf8mb4'BOTH'))),
  CONSTRAINT `chk_lab_disposition_decision` CHECK ((`decision` in (_utf8mb4'REWORK',_utf8mb4'REMAKE',_utf8mb4'CANCELLED'))),
  CONSTRAINT `chk_lab_disposition_rework` CHECK (((`decision` <> _utf8mb4'REWORK') or (`return_stage_id` is not null)))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Lab Leader''s decision on a defect report: Rework, Remake or Cancelled (Table 2.11, UC-LL-08).';

-- =====================================================================================
-- F. BẢO HÀNH
-- =====================================================================================

-- ----- warranty_ticket: Warranty record of a delivered order, created at Success Delivery or by CS/Lab (UC-CS-03, UC-CS-04); end date = delivered date + 12 months, not stored.
--   Tham chiếu tới:
--     created_by -> user_account  [N : 1, tuỳ chọn]
--     deleted_by -> user_account  [N : 1, tuỳ chọn]
--     rx_order_id -> rx_order  [N : 1]
CREATE TABLE `warranty_ticket` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `ticket_code` varchar(20) NOT NULL,
  `rx_order_id` bigint NOT NULL,
  `source` varchar(10) NOT NULL DEFAULT 'AUTO',
  `created_by` bigint DEFAULT NULL COMMENT 'NULL = system',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `deleted_at` datetime DEFAULT NULL,
  `deleted_by` bigint DEFAULT NULL,
  `delete_reason` varchar(255) DEFAULT NULL,
  `active_rx_order_id` bigint GENERATED ALWAYS AS ((case when (`deleted_at` is null) then `rx_order_id` else NULL end)) STORED,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_warranty_ticket_code` (`ticket_code`),
  UNIQUE KEY `uq_warranty_ticket_active_order` (`active_rx_order_id`),
  KEY `idx_warranty_ticket_rx_order` (`rx_order_id`),
  KEY `fk_warranty_ticket_created_by` (`created_by`),
  KEY `fk_warranty_ticket_deleted_by` (`deleted_by`),
  CONSTRAINT `fk_warranty_ticket_created_by` FOREIGN KEY (`created_by`) REFERENCES `user_account` (`id`),
  CONSTRAINT `fk_warranty_ticket_deleted_by` FOREIGN KEY (`deleted_by`) REFERENCES `user_account` (`id`),
  CONSTRAINT `fk_warranty_ticket_rx_order` FOREIGN KEY (`rx_order_id`) REFERENCES `rx_order` (`id`),
  CONSTRAINT `chk_warranty_ticket_code_format` CHECK (regexp_like(`ticket_code`,_utf8mb4'^WT-[0-9]{4}-[0-9]{3,}$')),
  CONSTRAINT `chk_warranty_ticket_delete_metadata` CHECK ((((`deleted_at` is null) and (`deleted_by` is null) and (`delete_reason` is null)) or ((`deleted_at` is not null) and (`deleted_by` is not null) and (`delete_reason` is not null) and (char_length(trim(`delete_reason`)) > 0)))),
  CONSTRAINT `chk_warranty_ticket_manual` CHECK (((`source` = _utf8mb4'AUTO') or (`created_by` is not null))),
  CONSTRAINT `chk_warranty_ticket_source` CHECK ((`source` in (_utf8mb4'AUTO',_utf8mb4'MANUAL')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Warranty record of a delivered order, created at Success Delivery or by CS/Lab (UC-CS-03, UC-CS-04); end date = delivered date + 12 months, not stored.';

-- ----- warranty_request: Claim on a lens of a delivered order (Table 2.12): RequestStatus + ProcessingStatus.
--   Tham chiếu tới:
--     defect_group_id -> defect_group  [N : 1]
--     order_item_id -> order_item  [N : 1]
--     qc_by -> employee  [N : 1, tuỳ chọn]
--     received_by -> user_account  [N : 1, tuỳ chọn]
--     released_by -> user_account  [N : 1, tuỳ chọn]
--     requested_by -> user_account  [N : 1]
--   Được tham chiếu bởi:
--     approval_request.warranty_request_id  [1 : N]
--     attachment.warranty_request_id  [1 : N]
--     production_job.warranty_request_id  [1 : 1]
--     rx_order.warranty_request_id  [1 : N]
CREATE TABLE `warranty_request` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `request_code` varchar(20) NOT NULL,
  `order_item_id` bigint NOT NULL,
  `eye` varchar(4) NOT NULL,
  `defect_group_id` bigint NOT NULL,
  `description` varchar(500) NOT NULL,
  `old_lens_status` varchar(20) NOT NULL DEFAULT 'NOT_SENT',
  `physical_lens_reason` varchar(500) DEFAULT NULL,
  `physical_lens_requested_by` bigint DEFAULT NULL,
  `physical_lens_requested_at` datetime DEFAULT NULL,
  `old_lens_received_by` bigint DEFAULT NULL,
  `old_lens_received_at` datetime DEFAULT NULL,
  `request_status` varchar(20) NOT NULL DEFAULT 'SUBMITTED',
  `processing_status` varchar(20) DEFAULT NULL,
  `warranty_result` varchar(20) DEFAULT NULL,
  `cs_reject_reason` varchar(255) DEFAULT NULL,
  `qc_conclusion` varchar(500) DEFAULT NULL,
  `fault_attribution` varchar(20) DEFAULT NULL,
  `agreed_with_lab_leader` tinyint(1) NOT NULL DEFAULT '0',
  `qc_by` bigint DEFAULT NULL,
  `qc_at` datetime DEFAULT NULL,
  `price_type` varchar(15) DEFAULT NULL,
  `price_per_eye` decimal(15,0) DEFAULT NULL,
  `dealer_agreed_at` datetime DEFAULT NULL,
  `requested_by` bigint NOT NULL,
  `requested_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `received_by` bigint DEFAULT NULL,
  `received_at` datetime DEFAULT NULL,
  `released_by` bigint DEFAULT NULL,
  `released_at` datetime DEFAULT NULL,
  `closed_at` datetime DEFAULT NULL,
  `close_reason` varchar(255) DEFAULT NULL,
  `open_key` varchar(30) GENERATED ALWAYS AS ((case when ((`request_status` in (_utf8mb4'SUBMITTED',_utf8mb4'ACCEPTED')) and ((`processing_status` is null) or (`processing_status` not in (_utf8mb4'CLOSED',_utf8mb4'REJECTED')))) then concat(`order_item_id`,_utf8mb4':',`eye`) end)) STORED,
  `version` int NOT NULL DEFAULT '0' COMMENT 'optimistic lock (JPA @Version)',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_warranty_request_code` (`request_code`),
  UNIQUE KEY `uq_warranty_request_open` (`open_key`),
  KEY `idx_warranty_request_status` (`request_status`,`processing_status`),
  KEY `idx_warranty_request_requested` (`requested_at`),
  KEY `fk_warranty_request_order_item` (`order_item_id`),
  KEY `fk_warranty_request_defect_group` (`defect_group_id`),
  KEY `fk_warranty_request_qc_by` (`qc_by`),
  KEY `fk_warranty_request_requested_by` (`requested_by`),
  KEY `fk_warranty_request_received_by` (`received_by`),
  KEY `fk_warranty_request_released_by` (`released_by`),
  KEY `fk_warranty_request_physical_lens_by` (`physical_lens_requested_by`),
  KEY `fk_warranty_request_old_lens_received_by` (`old_lens_received_by`),
  CONSTRAINT `fk_warranty_request_defect_group` FOREIGN KEY (`defect_group_id`) REFERENCES `defect_group` (`id`),
  CONSTRAINT `fk_warranty_request_order_item` FOREIGN KEY (`order_item_id`) REFERENCES `order_item` (`id`),
  CONSTRAINT `fk_warranty_request_qc_by` FOREIGN KEY (`qc_by`) REFERENCES `employee` (`id`),
  CONSTRAINT `fk_warranty_request_received_by` FOREIGN KEY (`received_by`) REFERENCES `user_account` (`id`),
  CONSTRAINT `fk_warranty_request_released_by` FOREIGN KEY (`released_by`) REFERENCES `user_account` (`id`),
  CONSTRAINT `fk_warranty_request_physical_lens_by` FOREIGN KEY (`physical_lens_requested_by`) REFERENCES `user_account` (`id`),
  CONSTRAINT `fk_warranty_request_old_lens_received_by` FOREIGN KEY (`old_lens_received_by`) REFERENCES `user_account` (`id`),
  CONSTRAINT `fk_warranty_request_requested_by` FOREIGN KEY (`requested_by`) REFERENCES `user_account` (`id`),
  CONSTRAINT `chk_warranty_request_code_format` CHECK (regexp_like(`request_code`,_utf8mb4'^WR-[0-9]{4}-[0-9]{3,}$')),
  CONSTRAINT `chk_warranty_request_cs_reject` CHECK (((`request_status` <> _utf8mb4'REJECTED_BY_CS') or (`cs_reject_reason` is not null))),
  CONSTRAINT `chk_warranty_request_eye` CHECK ((`eye` in (_utf8mb4'R',_utf8mb4'L',_utf8mb4'BOTH'))),
  CONSTRAINT `chk_warranty_request_old_lens` CHECK ((`old_lens_status` in (_utf8mb4'NOT_SENT',_utf8mb4'WILL_BE_SENT',_utf8mb4'WAITING_RETURN',_utf8mb4'SENT_BACK',_utf8mb4'RECEIVED_AT_LAB'))),
  CONSTRAINT `chk_warranty_request_price` CHECK (((`price_type` is null) or ((`price_type` in (_utf8mb4'STANDARD',_utf8mb4'PREFERENTIAL')) and (`price_per_eye` > 0)))),
  CONSTRAINT `chk_warranty_request_processing` CHECK (((`processing_status` is null) or (`processing_status` in (_utf8mb4'AWAITING_QC',_utf8mb4'APPROVED_FREE',_utf8mb4'CHARGEABLE',_utf8mb4'REJECTED',_utf8mb4'IN_PRODUCTION',_utf8mb4'CLOSED')))),
  CONSTRAINT `chk_warranty_request_processing_accepted` CHECK (((`request_status` = _utf8mb4'ACCEPTED') = (`processing_status` is not null))),
  CONSTRAINT `chk_warranty_request_qc` CHECK (((`processing_status` is null) or (`processing_status` = _utf8mb4'AWAITING_QC') or ((`warranty_result` is not null) and (`qc_by` is not null) and (`qc_at` is not null)))),
  CONSTRAINT `chk_warranty_request_released` CHECK (((`processing_status` is null) or (`processing_status` <> _utf8mb4'IN_PRODUCTION') or ((`released_by` is not null) and (`released_at` is not null)))),
  CONSTRAINT `chk_warranty_request_result` CHECK (((`warranty_result` is null) or (`warranty_result` in (_utf8mb4'FREE',_utf8mb4'CHARGEABLE',_utf8mb4'REJECTED')))),
  CONSTRAINT `chk_warranty_request_status` CHECK ((`request_status` in (_utf8mb4'SUBMITTED',_utf8mb4'CANCELLED',_utf8mb4'REJECTED_BY_CS',_utf8mb4'ACCEPTED')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Claim on a lens of a delivered order (Table 2.12): RequestStatus + ProcessingStatus.';

-- =====================================================================================
-- G. THANH TOÁN
-- =====================================================================================

-- ----- payment_request: Payment by bank transfer: created by Sales, evidence submitted, confirmed by the Accountant (UC-SL-07..10, UC-AC-08..10).
--   Tham chiếu tới:
--     cancelled_by -> user_account  [N : 1, tuỳ chọn]
--     created_by -> user_account  [N : 1]
--     dealer_id -> dealer  [N : 1]
--     decided_by -> user_account  [N : 1, tuỳ chọn]
--     evidence_submitted_by -> user_account  [N : 1, tuỳ chọn]
--   Được tham chiếu bởi:
--     attachment.payment_request_id  [1 : N]
--     payment_allocation.payment_request_id  [1 : N]
CREATE TABLE `payment_request` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `request_code` varchar(20) NOT NULL,
  `dealer_id` bigint NOT NULL,
  `request_amount` decimal(15,0) NOT NULL,
  `transfer_content` varchar(50) NOT NULL COMMENT 'PR{YYMM}{Seq} {DealerCode}, letters/digits/space only (GBR-CM-28)',
  `note` varchar(255) DEFAULT NULL,
  `status` varchar(20) NOT NULL DEFAULT 'WAITING_EVIDENCE',
  `debt_at_creation` decimal(15,0) NOT NULL COMMENT 'snapshot shown to the Sales',
  `evidence_submitted_at` datetime DEFAULT NULL,
  `evidence_submitted_by` bigint DEFAULT NULL,
  `actual_amount` decimal(15,0) DEFAULT NULL,
  `received_date` date DEFAULT NULL,
  `bank_ref` varchar(50) DEFAULT NULL,
  `created_by` bigint NOT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `decided_by` bigint DEFAULT NULL,
  `decided_at` datetime DEFAULT NULL,
  `reject_reason` varchar(255) DEFAULT NULL,
  `cancelled_at` datetime DEFAULT NULL,
  `cancelled_by` bigint DEFAULT NULL,
  `cancel_reason` varchar(255) DEFAULT NULL,
  `confirmed_ref_key` varchar(50) GENERATED ALWAYS AS ((case when (`status` = _utf8mb4'CONFIRMED') then `bank_ref` end)) STORED,
  `version` int NOT NULL DEFAULT '0' COMMENT 'optimistic lock (JPA @Version)',
  `transfer_date` date DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_payment_request_code` (`request_code`),
  UNIQUE KEY `uq_payment_request_transfer` (`transfer_content`),
  UNIQUE KEY `uq_payment_request_bank_ref` (`confirmed_ref_key`),
  KEY `idx_payment_request_dealer_status` (`dealer_id`,`status`),
  KEY `idx_payment_request_status_created` (`status`,`created_at`),
  KEY `fk_payment_request_created_by` (`created_by`),
  KEY `fk_payment_request_evidence_submitted_by` (`evidence_submitted_by`),
  KEY `fk_payment_request_decided_by` (`decided_by`),
  KEY `fk_payment_request_cancelled_by` (`cancelled_by`),
  CONSTRAINT `fk_payment_request_cancelled_by` FOREIGN KEY (`cancelled_by`) REFERENCES `user_account` (`id`),
  CONSTRAINT `fk_payment_request_created_by` FOREIGN KEY (`created_by`) REFERENCES `user_account` (`id`),
  CONSTRAINT `fk_payment_request_dealer` FOREIGN KEY (`dealer_id`) REFERENCES `dealer` (`id`),
  CONSTRAINT `fk_payment_request_decided_by` FOREIGN KEY (`decided_by`) REFERENCES `user_account` (`id`),
  CONSTRAINT `fk_payment_request_evidence_submitted_by` FOREIGN KEY (`evidence_submitted_by`) REFERENCES `user_account` (`id`),
  CONSTRAINT `chk_payment_request_amount` CHECK (((`request_amount` > 0) and ((`actual_amount` is null) or (`actual_amount` > 0)))),
  CONSTRAINT `chk_payment_request_cancelled` CHECK (((`status` <> _latin1'CANCELLED') or ((`cancelled_at` is not null) and (`cancel_reason` is not null)))),
  CONSTRAINT `chk_payment_request_code_format` CHECK (regexp_like(`request_code`,_utf8mb4'^PR-[0-9]{4}-[0-9]{3,}$')),
  CONSTRAINT `chk_payment_request_confirmed` CHECK (((`status` <> _utf8mb4'CONFIRMED') or ((`actual_amount` is not null) and (`received_date` is not null) and (`bank_ref` is not null) and (`decided_by` is not null) and (`decided_at` is not null)))),
  CONSTRAINT `chk_payment_request_evidence` CHECK (((`status` in (_utf8mb4'WAITING_EVIDENCE',_utf8mb4'CANCELLED')) or (`evidence_submitted_at` is not null))),
  CONSTRAINT `chk_payment_request_four_eyes` CHECK (((`decided_by` is null) or (`decided_by` <> `created_by`))),
  CONSTRAINT `chk_payment_request_rejected` CHECK (((`status` <> _utf8mb4'REJECTED') or ((`reject_reason` is not null) and (`decided_by` is not null)))),
  CONSTRAINT `chk_payment_request_status` CHECK ((`status` in (_utf8mb4'WAITING_EVIDENCE',_utf8mb4'EVIDENCE_SUBMITTED',_utf8mb4'CONFIRMED',_utf8mb4'REJECTED',_utf8mb4'CANCELLED'))),
  CONSTRAINT `chk_payment_request_transfer_format` CHECK (regexp_like(`transfer_content`,_utf8mb4'^PR[0-9]{7,} [A-Za-z0-9]+$'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Payment by bank transfer: created by Sales, evidence submitted, confirmed by the Accountant (UC-SL-07..10, UC-AC-08..10).';

-- ----- payment_allocation: Part of a confirmed payment allocated to a delivered order, oldest due date first (DR-17, GBR-AC-09).
--   Tham chiếu tới:
--     payment_request_id -> payment_request  [N : 1]
--     rx_order_id -> rx_order  [N : 1]
CREATE TABLE `payment_allocation` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `payment_request_id` bigint NOT NULL,
  `rx_order_id` bigint NOT NULL,
  `amount` decimal(15,0) NOT NULL,
  `allocated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_payment_allocation` (`payment_request_id`,`rx_order_id`),
  KEY `idx_payment_allocation_order` (`rx_order_id`),
  CONSTRAINT `fk_payment_allocation_payment_request` FOREIGN KEY (`payment_request_id`) REFERENCES `payment_request` (`id`),
  CONSTRAINT `fk_payment_allocation_rx_order` FOREIGN KEY (`rx_order_id`) REFERENCES `rx_order` (`id`),
  CONSTRAINT `chk_payment_allocation_amount` CHECK ((`amount` > 0))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Part of a confirmed payment allocated to a delivered order, oldest due date first (DR-17, GBR-AC-09).';

-- =====================================================================================
-- H. DÙNG CHUNG
-- =====================================================================================

-- ----- code_sequence: Counters for business codes: order code per month (GBR-CM-16) and other codes per month or per day (GBR-CM-28). Incremented atomically with INSERT ... ON DUPLICATE KEY UPDATE last_seq = LAST_INSERT_ID(last_seq + 1).
CREATE TABLE `code_sequence` (
  `code_type` varchar(10) NOT NULL COMMENT 'ORDER, CR, AP, PR, WT, WR, SH, HC, AR',
  `period` varchar(6) NOT NULL COMMENT 'YYMM (Vietnam time); YYMMDD for coating batches HC, AR',
  `last_seq` int NOT NULL DEFAULT '0',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`code_type`,`period`),
  CONSTRAINT `chk_code_sequence_period` CHECK ((regexp_like(`period`,_utf8mb4'^[0-9]{4}([0-9]{2})?$') and ((char_length(`period`) = 6) = (`code_type` in (_utf8mb4'HC',_utf8mb4'AR'))))),
  CONSTRAINT `chk_code_sequence_seq` CHECK ((`last_seq` >= 0)),
  CONSTRAINT `chk_code_sequence_type` CHECK ((`code_type` in (_latin1'ORDER',_latin1'CR',_latin1'AP',_latin1'PR',_latin1'WT',_latin1'WR',_latin1'SH',_latin1'HC',_latin1'AR',_latin1'DEALER_TMP')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Counters for business codes: order code per month (GBR-CM-16) and other codes per month or per day (GBR-CM-28). Incremented atomically with INSERT ... ON DUPLICATE KEY UPDATE last_seq = LAST_INSERT_ID(last_seq + 1).';

-- ----- attachment: File uploaded as proof or evidence; owned by exactly one record.
--   Tham chiếu tới:
--     credit_request_id -> credit_request  [N : 1, tuỳ chọn]
--     dealer_id -> dealer  [N : 1, tuỳ chọn]
--     defect_report_id -> defect_report  [N : 1, tuỳ chọn]
--     delivery_id -> delivery  [N : 1, tuỳ chọn]
--     payment_request_id -> payment_request  [N : 1, tuỳ chọn]
--     rx_order_id -> rx_order  [N : 1, tuỳ chọn]
--     uploaded_by -> user_account  [N : 1]
--     warranty_request_id -> warranty_request  [N : 1, tuỳ chọn]
CREATE TABLE `attachment` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `file_url` varchar(500) NOT NULL,
  `file_name` varchar(255) NOT NULL,
  `mime_type` varchar(50) DEFAULT NULL,
  `file_size` int DEFAULT NULL,
  `delivery_id` bigint DEFAULT NULL,
  `defect_report_id` bigint DEFAULT NULL,
  `warranty_request_id` bigint DEFAULT NULL,
  `payment_request_id` bigint DEFAULT NULL,
  `credit_request_id` bigint DEFAULT NULL,
  `dealer_id` bigint DEFAULT NULL,
  `rx_order_id` bigint DEFAULT NULL COMMENT 'product photo attached to the order (UC-DE-01)',
  `uploaded_by` bigint NOT NULL,
  `uploaded_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_attachment_rx_order` (`rx_order_id`),
  KEY `fk_attachment_delivery` (`delivery_id`),
  KEY `fk_attachment_defect_report` (`defect_report_id`),
  KEY `fk_attachment_warranty_request` (`warranty_request_id`),
  KEY `fk_attachment_payment_request` (`payment_request_id`),
  KEY `fk_attachment_uploaded_by` (`uploaded_by`),
  KEY `idx_attachment_credit_request` (`credit_request_id`),
  KEY `idx_attachment_dealer` (`dealer_id`),
  CONSTRAINT `fk_attachment_credit_request` FOREIGN KEY (`credit_request_id`) REFERENCES `credit_request` (`id`),
  CONSTRAINT `fk_attachment_dealer` FOREIGN KEY (`dealer_id`) REFERENCES `dealer` (`id`),
  CONSTRAINT `fk_attachment_defect_report` FOREIGN KEY (`defect_report_id`) REFERENCES `defect_report` (`id`),
  CONSTRAINT `fk_attachment_delivery` FOREIGN KEY (`delivery_id`) REFERENCES `delivery` (`id`),
  CONSTRAINT `fk_attachment_payment_request` FOREIGN KEY (`payment_request_id`) REFERENCES `payment_request` (`id`),
  CONSTRAINT `fk_attachment_rx_order` FOREIGN KEY (`rx_order_id`) REFERENCES `rx_order` (`id`),
  CONSTRAINT `fk_attachment_uploaded_by` FOREIGN KEY (`uploaded_by`) REFERENCES `user_account` (`id`),
  CONSTRAINT `fk_attachment_warranty_request` FOREIGN KEY (`warranty_request_id`) REFERENCES `warranty_request` (`id`),
  CONSTRAINT `chk_attachment_owner` CHECK (((((((((`delivery_id` is not null) + (`defect_report_id` is not null)) + (`warranty_request_id` is not null)) + (`payment_request_id` is not null)) + (`credit_request_id` is not null)) + (`dealer_id` is not null)) + (`rx_order_id` is not null)) = 1)),
  CONSTRAINT `chk_attachment_size` CHECK (((`file_size` is null) or (`file_size` <= 10485760)))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='File uploaded as proof or evidence; owned by exactly one record.';

-- ----- system_parameter: Configurable value used by the business rules (DR-26, UC-SA-13, GBR-SA-06).
--   Tham chiếu tới:
--     updated_by -> user_account  [N : 1, tuỳ chọn]
CREATE TABLE `system_parameter` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `param_key` varchar(60) NOT NULL,
  `param_value` varchar(255) NOT NULL,
  `value_type` varchar(10) NOT NULL DEFAULT 'INT',
  `min_value` varchar(30) DEFAULT NULL,
  `max_value` varchar(30) DEFAULT NULL,
  `unit` varchar(10) DEFAULT NULL,
  `description` varchar(255) DEFAULT NULL,
  `updated_by` bigint DEFAULT NULL,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `version` int NOT NULL DEFAULT '0' COMMENT 'optimistic lock (JPA @Version)',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_system_parameter_key` (`param_key`),
  KEY `fk_system_parameter_updated_by` (`updated_by`),
  CONSTRAINT `fk_system_parameter_updated_by` FOREIGN KEY (`updated_by`) REFERENCES `user_account` (`id`),
  CONSTRAINT `chk_system_parameter_type` CHECK ((`value_type` in (_utf8mb4'INT',_utf8mb4'DECIMAL',_utf8mb4'STRING',_utf8mb4'BOOLEAN')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Configurable value used by the business rules (DR-26, UC-SA-13, GBR-SA-06).';

-- =====================================================================================
-- T. KỸ THUẬT (token, đăng nhập, Envers)
-- =====================================================================================

-- ----- refresh_token: Refresh token of a web session; revoked on logout or lock (GBR-AU-01).
--   Tham chiếu tới:
--     user_id -> user_account  [N : 1]
CREATE TABLE `refresh_token` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` bigint NOT NULL,
  `token_hash` varchar(255) NOT NULL,
  `expires_at` datetime NOT NULL,
  `revoked_at` datetime DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_refresh_token_hash` (`token_hash`),
  KEY `fk_refresh_token_user` (`user_id`),
  CONSTRAINT `fk_refresh_token_user` FOREIGN KEY (`user_id`) REFERENCES `user_account` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Refresh token of a web session; revoked on logout or lock (GBR-AU-01).';

-- ----- auth_event: Sign-in, lock, password and export events (append-only log; no FK on purpose).
CREATE TABLE `auth_event` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` bigint DEFAULT NULL,
  `login_name` varchar(50) DEFAULT NULL,
  `event_type` varchar(30) NOT NULL,
  `detail` varchar(500) DEFAULT NULL,
  `ip_address` varchar(45) DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_auth_event_user_time` (`user_id`,`created_at`),
  CONSTRAINT `chk_auth_event_type` CHECK ((`event_type` in (_utf8mb4'LOGIN_SUCCESS',_utf8mb4'LOGIN_FAILED',_utf8mb4'ACCOUNT_LOCKED',_utf8mb4'PASSWORD_CHANGED',_utf8mb4'PASSWORD_RESET',_utf8mb4'PIN_RESET',_utf8mb4'EXPORT')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Sign-in, lock, password and export events (append-only log; no FK on purpose).';

-- ----- audit_revision: Hibernate Envers revision (one per business transaction); *_AUD tables are generated by Envers.
--   Được tham chiếu bởi:
--     audit_revision_entity.rev  [1 : N]
--   Được tham chiếu bởi 20 bảng *_aud (cột rev)
CREATE TABLE `audit_revision` (
  `id` int NOT NULL AUTO_INCREMENT,
  `timestamp` bigint NOT NULL COMMENT 'epoch millis',
  `user_id` bigint DEFAULT NULL,
  `reason` varchar(500) DEFAULT NULL,
  `ip_address` varchar(45) DEFAULT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Hibernate Envers revision (one per business transaction); *_AUD tables are generated by Envers.';

-- ----- audit_revision_entity: Entities changed in an Envers revision.
--   Tham chiếu tới:
--     rev -> audit_revision  [N : 1]
CREATE TABLE `audit_revision_entity` (
  `rev` int NOT NULL,
  `entity_name` varchar(255) NOT NULL,
  PRIMARY KEY (`rev`,`entity_name`),
  CONSTRAINT `fk_audit_revision_entity_rev` FOREIGN KEY (`rev`) REFERENCES `audit_revision` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Entities changed in an Envers revision.';

-- =====================================================================================
-- Z. LỊCH SỬ THAY ĐỔI (Hibernate Envers *_aud)
-- =====================================================================================

CREATE TABLE `additional_service_aud` (
  `id` bigint NOT NULL,
  `REV` int NOT NULL,
  `REVTYPE` tinyint DEFAULT NULL,
  `service_code` char(6) DEFAULT NULL,
  `name` varchar(150) DEFAULT NULL,
  `service_group_id` bigint DEFAULT NULL,
  `retail_price` decimal(15,0) DEFAULT NULL,
  `price_unit` varchar(10) DEFAULT NULL,
  `is_mirror_coating` tinyint(1) DEFAULT NULL,
  `tint_type` varchar(20) DEFAULT NULL,
  `is_mandatory_over_limit` tinyint(1) DEFAULT NULL,
  `note` varchar(255) DEFAULT NULL,
  `status` varchar(20) DEFAULT NULL,
  `created_by` bigint DEFAULT NULL,
  `updated_by` bigint DEFAULT NULL,
  `created_at` datetime DEFAULT NULL,
  `updated_at` datetime DEFAULT NULL,
  `version` int DEFAULT NULL,
  PRIMARY KEY (`id`,`REV`),
  KEY `fk_additional_service_aud_rev` (`REV`),
  CONSTRAINT `fk_additional_service_aud_rev` FOREIGN KEY (`REV`) REFERENCES `audit_revision` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='UC-SA-10 service history; group id is snapshotted and the reason lives on audit_revision.';

CREATE TABLE `approval_request_aud` (
  `id` bigint NOT NULL,
  `REV` int NOT NULL,
  `REVTYPE` tinyint DEFAULT NULL,
  `request_code` varchar(20) DEFAULT NULL,
  `request_type` varchar(20) DEFAULT NULL,
  `dealer_id` bigint DEFAULT NULL,
  `rx_order_id` bigint DEFAULT NULL,
  `warranty_request_id` bigint DEFAULT NULL,
  `requested_value` decimal(15,2) DEFAULT NULL,
  `permitted_value` decimal(15,2) DEFAULT NULL,
  `reason` varchar(500) DEFAULT NULL,
  `status` varchar(20) DEFAULT NULL,
  `requested_by` bigint DEFAULT NULL,
  `requested_at` datetime DEFAULT NULL,
  `decided_by` bigint DEFAULT NULL,
  `decided_at` datetime DEFAULT NULL,
  `decision_note` varchar(500) DEFAULT NULL,
  `version` int DEFAULT NULL,
  `current_discount_pct` decimal(5,2) DEFAULT NULL,
  PRIMARY KEY (`id`,`REV`),
  KEY `fk_approval_request_aud_rev` (`REV`),
  CONSTRAINT `fk_approval_request_aud_rev` FOREIGN KEY (`REV`) REFERENCES `audit_revision` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='WHAT: Director approval snapshots; WHY: first decision is final and auditable.';

CREATE TABLE `credit_request_aud` (
  `id` bigint NOT NULL,
  `REV` int NOT NULL,
  `REVTYPE` tinyint DEFAULT NULL,
  `request_code` varchar(20) DEFAULT NULL,
  `dealer_id` bigint DEFAULT NULL,
  `rx_order_id` bigint DEFAULT NULL,
  `request_type` varchar(20) DEFAULT NULL,
  `proposed_limit` decimal(15,0) DEFAULT NULL,
  `approved_limit` decimal(15,0) DEFAULT NULL,
  `snap_credit_limit` decimal(15,0) DEFAULT NULL,
  `snap_current_debt` decimal(15,0) DEFAULT NULL,
  `snap_open_orders` decimal(15,0) DEFAULT NULL,
  `snap_credit_used` decimal(15,0) DEFAULT NULL,
  `snap_overdue_count` bigint DEFAULT NULL,
  `snap_overdue_amount` decimal(15,0) DEFAULT NULL,
  `reason` varchar(500) DEFAULT NULL,
  `status` varchar(20) DEFAULT NULL,
  `requested_by` bigint DEFAULT NULL,
  `requested_at` datetime DEFAULT NULL,
  `decided_by` bigint DEFAULT NULL,
  `decided_at` datetime DEFAULT NULL,
  `decision_note` varchar(500) DEFAULT NULL,
  `version` int DEFAULT NULL,
  PRIMARY KEY (`id`,`REV`),
  KEY `fk_credit_request_aud_rev` (`REV`),
  CONSTRAINT `fk_credit_request_aud_rev` FOREIGN KEY (`REV`) REFERENCES `audit_revision` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='WHAT: old/new credit-request decisions; WHY: GBR-AC-13 auditability.';

CREATE TABLE `dealer_aud` (
  `id` bigint NOT NULL,
  `REV` int NOT NULL,
  `REVTYPE` tinyint DEFAULT NULL,
  `dealer_code` varchar(20) DEFAULT NULL,
  `code_status` varchar(15) DEFAULT NULL,
  `name` varchar(150) DEFAULT NULL,
  `tax_code` varchar(13) DEFAULT NULL,
  `address` varchar(255) DEFAULT NULL,
  `phone` varchar(15) DEFAULT NULL,
  `email` varchar(100) DEFAULT NULL,
  `contact_person` varchar(100) DEFAULT NULL,
  `default_discount_pct` decimal(5,2) DEFAULT NULL,
  `credit_limit` decimal(15,0) DEFAULT NULL,
  `payment_term_days` int DEFAULT NULL,
  `status` varchar(20) DEFAULT NULL,
  `head_office_user_id` bigint DEFAULT NULL,
  `created_by` bigint DEFAULT NULL,
  `updated_by` bigint DEFAULT NULL,
  `created_at` datetime DEFAULT NULL,
  `updated_at` datetime DEFAULT NULL,
  `version` int DEFAULT NULL,
  `debt_note` varchar(500) DEFAULT NULL,
  `verified_by` bigint DEFAULT NULL,
  `verified_at` datetime DEFAULT NULL,
  PRIMARY KEY (`id`,`REV`),
  KEY `fk_dealer_aud_rev` (`REV`),
  CONSTRAINT `fk_dealer_aud_rev` FOREIGN KEY (`REV`) REFERENCES `audit_revision` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='UC-AC-14 and future dealer-finance history; actor, time and mandatory reason are stored on audit_revision.';

CREATE TABLE `defect_code_aud` (
  `id` bigint NOT NULL,
  `REV` int NOT NULL,
  `REVTYPE` tinyint DEFAULT NULL,
  `code` varchar(10) DEFAULT NULL,
  `defect_group_id` bigint DEFAULT NULL,
  `name` varchar(150) DEFAULT NULL,
  `is_active` tinyint(1) DEFAULT NULL,
  `updated_by` bigint DEFAULT NULL,
  `updated_at` datetime DEFAULT NULL,
  `version` int DEFAULT NULL,
  PRIMARY KEY (`id`,`REV`),
  KEY `fk_defect_code_aud_rev` (`REV`),
  CONSTRAINT `fk_defect_code_aud_rev` FOREIGN KEY (`REV`) REFERENCES `audit_revision` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='WHAT: defect-code old/new values; WHY: used codes cannot be silently repurposed.';

CREATE TABLE `defect_group_aud` (
  `id` bigint NOT NULL,
  `REV` int NOT NULL,
  `REVTYPE` tinyint DEFAULT NULL,
  `code` varchar(10) DEFAULT NULL,
  `name` varchar(100) DEFAULT NULL,
  `is_active` tinyint(1) DEFAULT NULL,
  `version` int DEFAULT NULL,
  PRIMARY KEY (`id`,`REV`),
  KEY `fk_defect_group_aud_rev` (`REV`),
  CONSTRAINT `fk_defect_group_aud_rev` FOREIGN KEY (`REV`) REFERENCES `audit_revision` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='WHAT: defect-group rename history; WHY: reports must retain an attributable master-data change.';

CREATE TABLE `employee_aud` (
  `id` bigint NOT NULL,
  `REV` int NOT NULL,
  `REVTYPE` tinyint DEFAULT NULL,
  `user_id` bigint DEFAULT NULL,
  `employee_code` varchar(20) DEFAULT NULL,
  `sales_code` varchar(20) DEFAULT NULL,
  `full_name` varchar(100) DEFAULT NULL,
  `phone` varchar(15) DEFAULT NULL,
  `department` varchar(30) DEFAULT NULL,
  `position` varchar(50) DEFAULT NULL,
  `status` varchar(20) DEFAULT NULL,
  `created_by` bigint DEFAULT NULL,
  `updated_by` bigint DEFAULT NULL,
  `created_at` datetime DEFAULT NULL,
  `updated_at` datetime DEFAULT NULL,
  `version` int DEFAULT NULL,
  PRIMARY KEY (`id`,`REV`),
  KEY `fk_employee_aud_rev` (`REV`),
  CONSTRAINT `fk_employee_aud_rev` FOREIGN KEY (`REV`) REFERENCES `audit_revision` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Employee history without station PIN hashes.';

CREATE TABLE `lens_product_aud` (
  `id` bigint NOT NULL,
  `REV` int NOT NULL,
  `REVTYPE` tinyint DEFAULT NULL,
  `daisy_code` varchar(30) DEFAULT NULL,
  `name_daisy` varchar(150) DEFAULT NULL,
  `lw_code` varchar(20) DEFAULT NULL,
  `brand_id` bigint DEFAULT NULL,
  `lens_type_id` bigint DEFAULT NULL,
  `lens_design_id` bigint DEFAULT NULL,
  `vision_zone_id` bigint DEFAULT NULL,
  `refractive_index_id` bigint DEFAULT NULL,
  `lens_material_id` bigint DEFAULT NULL,
  `coating_id` bigint DEFAULT NULL,
  `lens_color_id` bigint DEFAULT NULL,
  `color_feature_id` bigint DEFAULT NULL,
  `retail_price_pair` decimal(15,0) DEFAULT NULL,
  `retail_price_piece` decimal(15,0) DEFAULT NULL,
  `status` varchar(20) DEFAULT NULL,
  `catalog_import_id` bigint DEFAULT NULL,
  `created_by` bigint DEFAULT NULL,
  `updated_by` bigint DEFAULT NULL,
  `created_at` datetime DEFAULT NULL,
  `updated_at` datetime DEFAULT NULL,
  `version` int DEFAULT NULL,
  PRIMARY KEY (`id`,`REV`),
  KEY `fk_lens_product_aud_rev` (`REV`),
  CONSTRAINT `fk_lens_product_aud_rev` FOREIGN KEY (`REV`) REFERENCES `audit_revision` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='UC-SA-11 lens history; lookup/import ids are snapshots and the mandatory change reason is on audit_revision.';

CREATE TABLE `payment_request_aud` (
  `id` bigint NOT NULL,
  `REV` int NOT NULL,
  `REVTYPE` tinyint DEFAULT NULL,
  `request_code` varchar(20) DEFAULT NULL,
  `dealer_id` bigint DEFAULT NULL,
  `request_amount` decimal(15,0) DEFAULT NULL,
  `transfer_content` varchar(50) DEFAULT NULL,
  `note` varchar(255) DEFAULT NULL,
  `status` varchar(20) DEFAULT NULL,
  `debt_at_creation` decimal(15,0) DEFAULT NULL,
  `evidence_submitted_at` datetime DEFAULT NULL,
  `evidence_submitted_by` bigint DEFAULT NULL,
  `actual_amount` decimal(15,0) DEFAULT NULL,
  `received_date` date DEFAULT NULL,
  `bank_ref` varchar(50) DEFAULT NULL,
  `created_by` bigint DEFAULT NULL,
  `created_at` datetime DEFAULT NULL,
  `decided_by` bigint DEFAULT NULL,
  `decided_at` datetime DEFAULT NULL,
  `reject_reason` varchar(255) DEFAULT NULL,
  `cancelled_at` datetime DEFAULT NULL,
  `version` int DEFAULT NULL,
  `transfer_date` date DEFAULT NULL,
  `cancelled_by` bigint DEFAULT NULL,
  `cancel_reason` varchar(255) DEFAULT NULL,
  PRIMARY KEY (`id`,`REV`),
  KEY `fk_payment_request_aud_rev` (`REV`),
  CONSTRAINT `fk_payment_request_aud_rev` FOREIGN KEY (`REV`) REFERENCES `audit_revision` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='WHAT: payment reconciliation history; WHY: four-eyes decisions must be traceable.';

CREATE TABLE `permission_aud` (
  `id` bigint NOT NULL,
  `REV` int NOT NULL,
  `REVTYPE` tinyint DEFAULT NULL,
  `code` varchar(60) DEFAULT NULL,
  `name` varchar(150) DEFAULT NULL,
  `permission_group` varchar(50) DEFAULT NULL,
  PRIMARY KEY (`id`,`REV`),
  KEY `fk_permission_aud_rev` (`REV`),
  CONSTRAINT `fk_permission_aud_rev` FOREIGN KEY (`REV`) REFERENCES `audit_revision` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Envers history for stable permission definitions.';

CREATE TABLE `price_list_aud` (
  `id` bigint NOT NULL,
  `REV` int NOT NULL,
  `REVTYPE` tinyint DEFAULT NULL,
  `version_code` varchar(20) DEFAULT NULL,
  `effective_from` date DEFAULT NULL,
  `status` varchar(20) DEFAULT NULL,
  `published_by` bigint DEFAULT NULL,
  `published_at` datetime DEFAULT NULL,
  `created_by` bigint DEFAULT NULL,
  `created_at` datetime DEFAULT NULL,
  `updated_at` datetime DEFAULT NULL,
  `version` int DEFAULT NULL,
  PRIMARY KEY (`id`,`REV`),
  KEY `fk_price_list_aud_rev` (`REV`),
  CONSTRAINT `fk_price_list_aud_rev` FOREIGN KEY (`REV`) REFERENCES `audit_revision` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='WHAT: price-list lifecycle history; WHY: publication changes commercial prices.';

CREATE TABLE `price_list_item_aud` (
  `id` bigint NOT NULL,
  `REV` int NOT NULL,
  `REVTYPE` tinyint DEFAULT NULL,
  `price_list_id` bigint DEFAULT NULL,
  `lens_product_id` bigint DEFAULT NULL,
  `additional_service_id` bigint DEFAULT NULL,
  `retail_price_pair` decimal(15,0) DEFAULT NULL,
  `retail_price_piece` decimal(15,0) DEFAULT NULL,
  PRIMARY KEY (`id`,`REV`),
  KEY `fk_price_list_item_aud_rev` (`REV`),
  CONSTRAINT `fk_price_list_item_aud_rev` FOREIGN KEY (`REV`) REFERENCES `audit_revision` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='WHAT: price values per version; WHY: old/new published prices must remain reconstructable.';

CREATE TABLE `production_step_aud` (
  `id` bigint NOT NULL,
  `REV` int NOT NULL,
  `REVTYPE` tinyint DEFAULT NULL,
  `stage_id` bigint DEFAULT NULL,
  `seq` int DEFAULT NULL,
  `name` varchar(60) DEFAULT NULL,
  `std_minutes` int DEFAULT NULL,
  `is_qc_step` tinyint(1) DEFAULT NULL,
  `is_active` tinyint(1) DEFAULT NULL,
  `version` int DEFAULT NULL,
  PRIMARY KEY (`id`,`REV`),
  KEY `fk_production_step_aud_rev` (`REV`),
  CONSTRAINT `fk_production_step_aud_rev` FOREIGN KEY (`REV`) REFERENCES `audit_revision` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='WHAT: production-step changes; WHY: timing/routing edits affect KPI and execution.';

CREATE TABLE `role_aud` (
  `id` bigint NOT NULL,
  `REV` int NOT NULL,
  `REVTYPE` tinyint DEFAULT NULL,
  `base_role_id` bigint DEFAULT NULL,
  `code` varchar(30) DEFAULT NULL,
  `name` varchar(100) DEFAULT NULL,
  `description` varchar(255) DEFAULT NULL,
  `is_default` tinyint(1) DEFAULT NULL,
  `is_active` tinyint(1) DEFAULT NULL,
  `deleted_at` datetime DEFAULT NULL,
  `created_at` datetime DEFAULT NULL,
  `updated_at` datetime DEFAULT NULL,
  `version` int DEFAULT NULL,
  PRIMARY KEY (`id`,`REV`),
  KEY `fk_role_aud_rev` (`REV`),
  CONSTRAINT `fk_role_aud_rev` FOREIGN KEY (`REV`) REFERENCES `audit_revision` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Envers history for roles; reason and actor are stored on audit_revision.';

CREATE TABLE `role_permission_aud` (
  `role_id` bigint NOT NULL,
  `permission_id` bigint NOT NULL,
  `REV` int NOT NULL,
  `REVTYPE` tinyint DEFAULT NULL,
  PRIMARY KEY (`role_id`,`permission_id`,`REV`),
  KEY `fk_role_permission_aud_rev` (`REV`),
  CONSTRAINT `fk_role_permission_aud_rev` FOREIGN KEY (`REV`) REFERENCES `audit_revision` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='History of permission changes on default and custom roles.';

CREATE TABLE `sales_assignment_aud` (
  `id` bigint NOT NULL,
  `REV` int NOT NULL,
  `REVTYPE` tinyint DEFAULT NULL,
  `dealer_id` bigint DEFAULT NULL,
  `sales_employee_id` bigint DEFAULT NULL,
  `start_at` datetime DEFAULT NULL,
  `end_at` datetime DEFAULT NULL,
  `reason` varchar(255) DEFAULT NULL,
  `assigned_by` bigint DEFAULT NULL,
  PRIMARY KEY (`id`,`REV`),
  KEY `fk_sales_assignment_aud_rev` (`REV`),
  CONSTRAINT `fk_sales_assignment_aud_rev` FOREIGN KEY (`REV`) REFERENCES `audit_revision` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='WHAT: Sales ownership history; WHY: reassignment needs user, time, values and reason.';

CREATE TABLE `system_parameter_aud` (
  `id` bigint NOT NULL,
  `REV` int NOT NULL,
  `REVTYPE` tinyint DEFAULT NULL,
  `param_key` varchar(60) DEFAULT NULL,
  `param_value` varchar(255) DEFAULT NULL,
  `value_type` varchar(10) DEFAULT NULL,
  `min_value` varchar(30) DEFAULT NULL,
  `max_value` varchar(30) DEFAULT NULL,
  `unit` varchar(10) DEFAULT NULL,
  `description` varchar(255) DEFAULT NULL,
  `updated_by` bigint DEFAULT NULL,
  `updated_at` datetime DEFAULT NULL,
  `version` int DEFAULT NULL,
  PRIMARY KEY (`id`,`REV`),
  KEY `fk_system_parameter_aud_rev` (`REV`),
  CONSTRAINT `fk_system_parameter_aud_rev` FOREIGN KEY (`REV`) REFERENCES `audit_revision` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Before/after history for UC-SA-13; the mandatory reason is stored on audit_revision.';

CREATE TABLE `technical_limit_aud` (
  `id` bigint NOT NULL,
  `REV` int NOT NULL,
  `REVTYPE` tinyint DEFAULT NULL,
  `lens_type_id` bigint DEFAULT NULL,
  `refractive_index_id` bigint DEFAULT NULL,
  `lens_design_id` bigint DEFAULT NULL,
  `sph_min` decimal(5,2) DEFAULT NULL,
  `sph_max` decimal(5,2) DEFAULT NULL,
  `cyl_min` decimal(5,2) DEFAULT NULL,
  `cyl_max` decimal(5,2) DEFAULT NULL,
  `mcomp` decimal(5,2) DEFAULT NULL,
  `is_active` tinyint(1) DEFAULT NULL,
  `updated_by` bigint DEFAULT NULL,
  `created_at` datetime DEFAULT NULL,
  `updated_at` datetime DEFAULT NULL,
  `version` int DEFAULT NULL,
  PRIMARY KEY (`id`,`REV`),
  KEY `fk_technical_limit_aud_rev` (`REV`),
  CONSTRAINT `fk_technical_limit_aud_rev` FOREIGN KEY (`REV`) REFERENCES `audit_revision` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='UC-SA-09 technical-limit history; lookup ids are snapshots and reason is on audit_revision.';

CREATE TABLE `user_account_aud` (
  `id` bigint NOT NULL,
  `REV` int NOT NULL,
  `REVTYPE` tinyint DEFAULT NULL,
  `username` varchar(50) DEFAULT NULL,
  `email` varchar(100) DEFAULT NULL,
  `phone` varchar(15) DEFAULT NULL,
  `status` varchar(20) DEFAULT NULL,
  `must_change_password` tinyint(1) DEFAULT NULL,
  `failed_login_count` tinyint DEFAULT NULL,
  `locked_until` datetime DEFAULT NULL,
  `last_login_at` datetime DEFAULT NULL,
  `auth_valid_after` datetime DEFAULT NULL,
  `created_by` bigint DEFAULT NULL,
  `updated_by` bigint DEFAULT NULL,
  `created_at` datetime DEFAULT NULL,
  `updated_at` datetime DEFAULT NULL,
  `deleted_at` datetime DEFAULT NULL,
  `version` int DEFAULT NULL,
  PRIMARY KEY (`id`,`REV`),
  KEY `fk_user_account_aud_rev` (`REV`),
  CONSTRAINT `fk_user_account_aud_rev` FOREIGN KEY (`REV`) REFERENCES `audit_revision` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Account history without password hashes; credential history is intentionally excluded.';

CREATE TABLE `user_role_aud` (
  `user_id` bigint NOT NULL,
  `role_id` bigint NOT NULL,
  `REV` int NOT NULL,
  `REVTYPE` tinyint DEFAULT NULL,
  `assigned_by` bigint DEFAULT NULL,
  `assigned_at` datetime DEFAULT NULL,
  PRIMARY KEY (`user_id`,`role_id`,`REV`),
  KEY `fk_user_role_aud_rev` (`REV`),
  CONSTRAINT `fk_user_role_aud_rev` FOREIGN KEY (`REV`) REFERENCES `audit_revision` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='History of role assignment and removal per user.';

SET FOREIGN_KEY_CHECKS = 1;

-- =====================================================================================
-- DỮ LIỆU DANH MỤC CỐ ĐỊNH (trạng thái, công đoạn, vai trò, mã lỗi, bộ đếm mã)
-- Code tham chiếu các id này qua hằng số trong entity/enums; không phải dữ liệu demo.
-- =====================================================================================
INSERT INTO `order_status` VALUES (1,'DRAFT','Draft');
INSERT INTO `order_status` VALUES (2,'PENDING','Pending');
INSERT INTO `order_status` VALUES (3,'RETURNED','Returned for clarification');
INSERT INTO `order_status` VALUES (4,'RECEIVED','Received');
INSERT INTO `order_status` VALUES (5,'WAITING_BLANK','Waiting Blank');
INSERT INTO `order_status` VALUES (7,'READY_FOR_PRODUCTION','Ready for production');
INSERT INTO `order_status` VALUES (8,'IN_PROCESS','In Process');
INSERT INTO `order_status` VALUES (9,'READY_TO_DELIVERY','Ready to Delivery');
INSERT INTO `order_status` VALUES (10,'ON_DELIVERING','On Delivering');
INSERT INTO `order_status` VALUES (11,'SUCCESS_DELIVERY','Success Delivery');
INSERT INTO `order_status` VALUES (12,'FAIL_DELIVERY','Fail Delivery');
INSERT INTO `order_status` VALUES (13,'WARRANTY_IN_PROGRESS','Warranty In Progress');
INSERT INTO `order_status` VALUES (14,'CANCELLED','Cancelled');
INSERT INTO `production_stage` VALUES (1,1,'Preparation',0,1);
INSERT INTO `production_stage` VALUES (2,2,'Surface',0,1);
INSERT INTO `production_stage` VALUES (3,3,'Hard Coat',1,1);
INSERT INTO `production_stage` VALUES (4,4,'AR Coat',1,1);
INSERT INTO `production_stage` VALUES (5,5,'Printing & Packing',0,1);
INSERT INTO `production_step` VALUES (1,1,1,'Chuẩn bị phôi',1,0,1,0);
INSERT INTO `production_step` VALUES (2,1,2,'Dán băng bảo vệ',1,0,1,0);
INSERT INTO `production_step` VALUES (3,1,3,'Gắn khối (blocking)',1,0,1,0);
INSERT INTO `production_step` VALUES (4,1,4,'Chờ sau gắn khối',60,0,1,0);
INSERT INTO `production_step` VALUES (5,2,1,'Mài tạo bề mặt',5,0,1,0);
INSERT INTO `production_step` VALUES (6,2,2,'Đánh bóng',2,0,1,0);
INSERT INTO `production_step` VALUES (7,2,3,'Khắc laser',2,0,1,0);
INSERT INTO `production_step` VALUES (8,2,4,'Gỡ khối (deblocking)',1,0,1,0);
INSERT INTO `production_step` VALUES (9,2,5,'Làm sạch',1,0,1,0);
INSERT INTO `production_step` VALUES (10,2,6,'Nhuộm màu (tuỳ chọn)',NULL,0,1,0);
INSERT INTO `production_step` VALUES (11,2,7,'QC1',NULL,1,1,0);
INSERT INTO `production_step` VALUES (12,3,1,'Phủ cứng',90,0,1,0);
INSERT INTO `production_step` VALUES (13,3,2,'Sấy (curing)',210,0,1,0);
INSERT INTO `production_step` VALUES (14,4,1,'Phủ AR (HMC)',90,0,1,0);
INSERT INTO `production_step` VALUES (15,5,1,'In tròng',2,0,1,0);
INSERT INTO `production_step` VALUES (16,4,2,'QC2',NULL,1,1,0);
INSERT INTO `production_step` VALUES (17,5,2,'Đóng gói',1,0,1,0);
INSERT INTO `role` VALUES (1,NULL,'DEALER','Dealer – Head Office','Dealer head-office account',1,1,NULL,'2026-11-28 02:49:43','2026-11-28 02:49:43',0);
INSERT INTO `role` VALUES (2,NULL,'BRANCH','Dealer – Branch','Dealer branch account',1,1,NULL,'2026-11-28 02:49:43','2026-11-28 02:49:43',0);
INSERT INTO `role` VALUES (3,NULL,'SALES','Sales','Sales staff',1,1,NULL,'2026-11-28 02:49:43','2026-11-28 02:49:43',0);
INSERT INTO `role` VALUES (4,NULL,'CS','CS/Lab','Customer service / lab office',1,1,NULL,'2026-11-28 02:49:43','2026-11-28 02:49:43',0);
INSERT INTO `role` VALUES (5,NULL,'LAB_LEADER','Lab Leader','Head of the production lab',1,1,NULL,'2026-11-28 02:49:43','2026-11-28 02:49:43',0);
INSERT INTO `role` VALUES (6,NULL,'QC','QC','Quality control',1,1,NULL,'2026-11-28 02:49:43','2026-11-28 02:49:43',0);
INSERT INTO `role` VALUES (7,NULL,'WORKER','Production Worker','Shop-floor worker (station PIN)',1,1,NULL,'2026-11-28 02:49:43','2026-11-28 02:49:43',0);
INSERT INTO `role` VALUES (8,NULL,'ACCOUNTANT','Accountant','Accounting',1,1,NULL,'2026-11-28 02:49:43','2026-11-28 02:49:43',0);
INSERT INTO `role` VALUES (9,NULL,'DIRECTOR','Director','Board of Directors',1,1,NULL,'2026-11-28 02:49:43','2026-11-28 02:49:43',0);
INSERT INTO `role` VALUES (10,NULL,'ADMIN','System Admin','System administration and catalog',1,1,NULL,'2026-11-28 02:49:43','2026-11-28 02:49:43',0);
INSERT INTO `reason_category` VALUES (2,'Base curve incompatible with diopter');
INSERT INTO `reason_category` VALUES (3,'Center puncture risk');
INSERT INTO `reason_category` VALUES (1,'Exceeds CNC generator capacity');
INSERT INTO `reason_category` VALUES (4,'No compatible blank available');
INSERT INTO `reason_category` VALUES (5,'Other reason');
INSERT INTO `defect_group` VALUES (1,'G1','Thiết kế',1,0);
INSERT INTO `defect_group` VALUES (2,'G2','Sai thiết kế',1,0);
INSERT INTO `defect_group` VALUES (3,'G3','Sai nhập đơn',1,0);
INSERT INTO `defect_group` VALUES (4,'G4','Sai phôi',1,0);
INSERT INTO `defect_group` VALUES (5,'G5','Gia công bề mặt',1,0);
INSERT INTO `defect_group` VALUES (6,'G6','Phủ cứng',1,0);
INSERT INTO `defect_group` VALUES (7,'G7','Phủ chống phản quang',1,0);
INSERT INTO `defect_group` VALUES (8,'G8','Khác',1,0);
INSERT INTO `defect_code` VALUES (1,'DC01',1,'Lỗi thiết kế',1,NULL,'2026-07-01 08:00:00',0);
INSERT INTO `defect_code` VALUES (2,'DC02',2,'Sai thiết kế',1,NULL,'2026-07-01 08:00:00',0);
INSERT INTO `defect_code` VALUES (3,'DC03',3,'Sai nhập đơn',1,NULL,'2026-07-01 08:00:00',0);
INSERT INTO `defect_code` VALUES (4,'DC04',4,'Sai phôi',1,NULL,'2026-07-01 08:00:00',0);
INSERT INTO `defect_code` VALUES (5,'DC05',5,'Lỗi gia công bề mặt',1,NULL,'2026-07-01 08:00:00',0);
INSERT INTO `defect_code` VALUES (6,'DC06',6,'Lỗi phủ cứng',1,NULL,'2026-07-01 08:00:00',0);
INSERT INTO `defect_code` VALUES (7,'DC07',7,'Lỗi phủ chống phản quang',1,NULL,'2026-07-01 08:00:00',0);
INSERT INTO `defect_code` VALUES (8,'OTHER',8,'Lý do khác',1,NULL,'2026-07-01 08:00:00',0);
INSERT INTO `code_sequence` VALUES ('AP','2611',0,'2026-11-28 02:49:43');
INSERT INTO `code_sequence` VALUES ('AR','261128',0,'2026-11-28 02:49:43');
INSERT INTO `code_sequence` VALUES ('CR','2611',0,'2026-11-28 02:49:43');
INSERT INTO `code_sequence` VALUES ('DEALER_TMP','0000',0,'2026-11-28 02:49:45');
INSERT INTO `code_sequence` VALUES ('HC','261128',0,'2026-11-28 02:49:43');
INSERT INTO `code_sequence` VALUES ('ORDER','2611',0,'2026-11-28 02:49:43');
INSERT INTO `code_sequence` VALUES ('PR','2611',0,'2026-11-28 02:49:43');
INSERT INTO `code_sequence` VALUES ('SH','2611',0,'2026-11-28 02:49:43');
INSERT INTO `code_sequence` VALUES ('WR','2611',0,'2026-11-28 02:49:43');
INSERT INTO `code_sequence` VALUES ('WT','2611',0,'2026-11-28 02:49:43');
