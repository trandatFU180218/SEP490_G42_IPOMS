-- Review 1.1 staging demo data (ANONYMISED, ONE-TIME LOAD).
--
-- This file is deliberately outside docker/init-db: it must never be loaded in production or a
-- developer database automatically. Run it only after docker/init-db/01..12 on a disposable or
-- staging database. The same MySQL session must explicitly opt in first:
--
--   SET @IPOMS_DEMO_ENV = 'STAGING';
--   SOURCE docs/db/staging/review-1.1-demo.sql;
--
-- The loader stops when the opt-in is absent, the baseline is incomplete, or this data was already
-- loaded. It reuses the baseline role accounts and does not set, reset, or document any password.

USE `ipoms`;

DELIMITER $$
DROP PROCEDURE IF EXISTS demo_review_11_create_order$$
CREATE PROCEDURE demo_review_11_create_order(
    IN p_order_code VARCHAR(70),
    IN p_status_code VARCHAR(30),
    IN p_product_id BIGINT,
    IN p_submitted_at DATETIME,
    IN p_delivered_date DATETIME,
    IN p_note VARCHAR(500),
    IN p_urgent TINYINT,
    OUT p_order_id BIGINT,
    OUT p_item_id BIGINT,
    OUT p_right_eye_id BIGINT,
    OUT p_left_eye_id BIGINT
)
BEGIN
  DECLARE v_status_id BIGINT;
  DECLARE v_retail DECIMAL(15,0);

  SELECT id INTO v_status_id FROM order_status WHERE code = p_status_code;
  SELECT retail_price_pair INTO v_retail FROM lens_product WHERE id = p_product_id;

  INSERT INTO rx_order (
      order_code, dealer_id, branch_id, created_by, order_source, sales_employee_id,
      store_staff_name, customer_name, customer_phone, contact_address, order_status_id,
      is_urgent, requested_date, expected_date, discount_input, discount_pct,
      retail_total, discount_amount, total_amount, payment_term_days, note, submitted_at,
      delivered_date
  ) VALUES (
      p_order_code, 1, NULL, 9, 'DEALER', 4,
      'Nhan vien demo', 'Khach hang an danh', '0000000001', 'Dia chi demo, Viet Nam', v_status_id,
      p_urgent, DATE(p_submitted_at), DATE_ADD(DATE(p_submitted_at), INTERVAL 5 DAY),
      'PERCENT', 10.00, v_retail, ROUND(v_retail * 0.10), ROUND(v_retail * 0.90),
      CASE WHEN p_delivered_date IS NULL THEN NULL ELSE 30 END, p_note, p_submitted_at,
      p_delivered_date
  );
  SET p_order_id = LAST_INSERT_ID();

  INSERT INTO order_item (
      rx_order_id, line_no, lens_product_id, pair_type, quantity, unit_price, line_total,
      frame_type, frame_shape, frame_a, frame_b, frame_c, frame_d, note
  ) VALUES (
      p_order_id, 1, p_product_id, 'PAIR', 1, v_retail, v_retail,
      'FULL_RIM', 'Demo round', 52.0, 35.0, 18.0, 55.0, 'Review 1.1 anonymous demo'
  );
  SET p_item_id = LAST_INSERT_ID();

  INSERT INTO order_eye (
      order_item_id, side, sph, cyl, axis, pd_far, decentration, fitting_height, base, dia
  ) VALUES (p_item_id, 'R', -2.00, -0.50, 90, 31.5, 2.0, 20.0, 4.00, 70);
  SET p_right_eye_id = LAST_INSERT_ID();
  INSERT INTO order_eye (
      order_item_id, side, sph, cyl, axis, pd_far, decentration, fitting_height, base, dia
  ) VALUES (p_item_id, 'L', -1.75, -0.25, 85, 31.5, 2.0, 20.0, 4.00, 70);
  SET p_left_eye_id = LAST_INSERT_ID();

  INSERT INTO order_status_history (
      rx_order_id, from_status_id, to_status_id, changed_by, changed_at, reason
  ) VALUES (
      p_order_id, NULL, v_status_id, 9, p_submitted_at,
      CONCAT('Review 1.1 staging snapshot: ', p_status_code)
  );
END$$

DROP PROCEDURE IF EXISTS demo_review_11_add_job$$
CREATE PROCEDURE demo_review_11_add_job(
    IN p_order_id BIGINT,
    IN p_item_id BIGINT,
    IN p_right_eye_id BIGINT,
    IN p_left_eye_id BIGINT,
    IN p_job_no VARCHAR(20),
    IN p_has_ar TINYINT,
    IN p_progress VARCHAR(20),
    IN p_warranty_request_id BIGINT,
    OUT p_job_id BIGINT
)
BEGIN
  DECLARE v_blank_id BIGINT;
  DECLARE v_job_status VARCHAR(20);
  DECLARE v_lens_status VARCHAR(20);
  DECLARE v_right_lens_id BIGINT;
  DECLARE v_left_lens_id BIGINT;
  DECLARE v_stage3_finished TINYINT;
  DECLARE v_stage4_finished TINYINT;
  DECLARE v_stage5_state VARCHAR(20);
  DECLARE v_base_time DATETIME;

  SET v_blank_id = CASE WHEN p_has_ar = 1 THEN 3 ELSE 1 END;
  SET v_base_time = DATE_ADD('2026-11-10 08:00:00', INTERVAL p_order_id HOUR);
  SET v_stage3_finished = p_progress IN ('WAITING_QC2', 'PRINTING', 'READY', 'DELIVERED');
  SET v_stage4_finished = p_has_ar = 1 AND p_progress IN ('WAITING_QC2', 'PRINTING', 'READY', 'DELIVERED');
  SET v_stage5_state = CASE
      WHEN p_progress IN ('READY', 'DELIVERED') THEN 'FINISHED'
      WHEN p_progress = 'PRINTING' THEN 'IN_PROCESS'
      ELSE 'NOT_STARTED'
  END;
  SET v_job_status = CASE WHEN p_progress IN ('READY', 'DELIVERED') THEN 'COMPLETED' ELSE 'ACTIVE' END;
  SET v_lens_status = CASE p_progress
      WHEN 'WAITING_QC1' THEN 'WAITING_QC1'
      WHEN 'WAITING_QC2' THEN 'WAITING_QC2'
      WHEN 'PRINTING' THEN 'PASS_2'
      WHEN 'READY' THEN 'READY_TO_DELIVERY'
      -- DeliveryService changes the order/delivery state; current code keeps production lenses ready.
      WHEN 'DELIVERED' THEN 'READY_TO_DELIVERY'
      ELSE 'IN_PRODUCTION'
  END;

  INSERT INTO rx_order_stage (rx_order_id, stage_id, set_by, set_at)
  SELECT p_order_id, id, 6, v_base_time
  FROM production_stage
  WHERE stage_no IN (1, 2, 3, 5) OR (stage_no = 4 AND p_has_ar = 1);

  INSERT INTO production_job (
      order_item_id, job_no, attempt_no, attempt_type, warranty_request_id,
      job_active, status, approved_by, approved_at
  ) VALUES (
      p_item_id, p_job_no, 1,
      CASE WHEN p_warranty_request_id IS NULL THEN 'ORIGINAL' ELSE 'WARRANTY_REMAKE' END,
      p_warranty_request_id, 1, v_job_status, 6, v_base_time
  );
  SET p_job_id = LAST_INSERT_ID();

  INSERT INTO job_lens (production_job_id, order_eye_id, blank_id, lens_status)
  VALUES (p_job_id, p_right_eye_id, v_blank_id, v_lens_status);
  SET v_right_lens_id = LAST_INSERT_ID();
  INSERT INTO job_lens (production_job_id, order_eye_id, blank_id, lens_status)
  VALUES (p_job_id, p_left_eye_id, v_blank_id, v_lens_status);
  SET v_left_lens_id = LAST_INSERT_ID();

  -- Stage 1 and 2 have finished for all production snapshots created by this helper.
  INSERT INTO stage_execution (
      production_job_id, stage_id, seq, status, worker_id, started_at, completed_at, ng_qty, is_flagged
  ) VALUES
      (p_job_id, 1, 1, 'FINISHED', 8, v_base_time, DATE_ADD(v_base_time, INTERVAL 20 MINUTE), 0, 0),
      (p_job_id, 2, 2,
       CASE WHEN p_progress = 'READY_ONLY' THEN 'NOT_STARTED' ELSE 'FINISHED' END,
       CASE WHEN p_progress = 'READY_ONLY' THEN NULL ELSE 8 END,
       CASE WHEN p_progress = 'READY_ONLY' THEN NULL ELSE DATE_ADD(v_base_time, INTERVAL 25 MINUTE) END,
       CASE WHEN p_progress = 'READY_ONLY' THEN NULL ELSE DATE_ADD(v_base_time, INTERVAL 70 MINUTE) END,
       0, 0);

  INSERT INTO stage_execution (
      production_job_id, stage_id, seq, status, worker_id, started_at, completed_at, ng_qty, is_flagged
  ) VALUES (
      p_job_id, 3, 3,
      CASE WHEN v_stage3_finished = 1 THEN 'FINISHED' ELSE 'NOT_STARTED' END,
      CASE WHEN v_stage3_finished = 1 THEN 8 ELSE NULL END,
      CASE WHEN v_stage3_finished = 1 THEN DATE_ADD(v_base_time, INTERVAL 80 MINUTE) ELSE NULL END,
      CASE WHEN v_stage3_finished = 1 THEN DATE_ADD(v_base_time, INTERVAL 300 MINUTE) ELSE NULL END,
      0, 0
  );

  IF p_has_ar = 1 THEN
    INSERT INTO stage_execution (
        production_job_id, stage_id, seq, status, worker_id, started_at, completed_at, ng_qty, is_flagged
    ) VALUES (
        p_job_id, 4, 4,
        CASE WHEN v_stage4_finished = 1 THEN 'FINISHED' ELSE 'NOT_STARTED' END,
        CASE WHEN v_stage4_finished = 1 THEN 8 ELSE NULL END,
        CASE WHEN v_stage4_finished = 1 THEN DATE_ADD(v_base_time, INTERVAL 310 MINUTE) ELSE NULL END,
        CASE WHEN v_stage4_finished = 1 THEN DATE_ADD(v_base_time, INTERVAL 370 MINUTE) ELSE NULL END,
        0, 0
    );
  END IF;

  INSERT INTO stage_execution (
      production_job_id, stage_id, seq, status, worker_id, started_at, completed_at, ng_qty, is_flagged
  ) VALUES (
      p_job_id, 5, CASE WHEN p_has_ar = 1 THEN 5 ELSE 4 END, v_stage5_state,
      CASE WHEN v_stage5_state = 'NOT_STARTED' THEN NULL ELSE 8 END,
      CASE WHEN v_stage5_state = 'NOT_STARTED' THEN NULL ELSE DATE_ADD(v_base_time, INTERVAL 380 MINUTE) END,
      CASE WHEN v_stage5_state = 'FINISHED' THEN DATE_ADD(v_base_time, INTERVAL 400 MINUTE) ELSE NULL END,
      0, 0
  );

  IF p_progress IN ('WAITING_QC2', 'PRINTING', 'READY', 'DELIVERED') THEN
    INSERT INTO qc_inspection (
        job_lens_id, checkpoint, result, remarks, inspected_by, inspected_at
    ) VALUES
        (v_right_lens_id, 'QC1', 'PASS', 'Anonymous staging demo', 7, DATE_ADD(v_base_time, INTERVAL 75 MINUTE)),
        (v_left_lens_id,  'QC1', 'PASS', 'Anonymous staging demo', 7, DATE_ADD(v_base_time, INTERVAL 75 MINUTE));
  END IF;

  IF p_progress IN ('PRINTING', 'READY', 'DELIVERED') THEN
    INSERT INTO qc_inspection (
        job_lens_id, checkpoint, result, remarks, inspected_by, inspected_at
    ) VALUES
        (v_right_lens_id, 'QC2', 'PASS', 'Anonymous staging demo', 7, DATE_ADD(v_base_time, INTERVAL 375 MINUTE)),
        (v_left_lens_id,  'QC2', 'PASS', 'Anonymous staging demo', 7, DATE_ADD(v_base_time, INTERVAL 375 MINUTE));
  END IF;
END$$

DROP PROCEDURE IF EXISTS load_review_11_staging_demo$$
CREATE PROCEDURE load_review_11_staging_demo()
loader: BEGIN
  DECLARE v_order BIGINT;
  DECLARE v_item BIGINT;
  DECLARE v_right BIGINT;
  DECLARE v_left BIGINT;
  DECLARE v_job BIGINT;
  DECLARE v_order_completed_ar BIGINT;
  DECLARE v_item_completed_ar BIGINT;
  DECLARE v_right_completed_ar BIGINT;
  DECLARE v_left_completed_ar BIGINT;
  DECLARE v_order_completed_hc BIGINT;
  DECLARE v_item_completed_hc BIGINT;
  DECLARE v_right_completed_hc BIGINT;
  DECLARE v_left_completed_hc BIGINT;
  DECLARE v_order_completed_reject BIGINT;
  DECLARE v_item_completed_reject BIGINT;
  DECLARE v_right_completed_reject BIGINT;
  DECLARE v_left_completed_reject BIGINT;
  DECLARE v_request_free BIGINT;
  DECLARE v_request_chargeable BIGINT;
  DECLARE v_bh_order BIGINT;
  DECLARE v_bh_item BIGINT;
  DECLARE v_bh_right BIGINT;
  DECLARE v_bh_left BIGINT;
  DECLARE v_phase VARCHAR(64) DEFAULT 'preflight';
  DECLARE v_error TEXT;
  DECLARE v_error_with_phase TEXT;

  DECLARE EXIT HANDLER FOR SQLEXCEPTION
  BEGIN
    GET DIAGNOSTICS CONDITION 1 v_error = MESSAGE_TEXT;
    ROLLBACK;
    SET v_error_with_phase = CONCAT('Review 1.1 demo failed at ', v_phase, ': ', v_error);
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = v_error_with_phase;
  END;

  IF COALESCE(@IPOMS_DEMO_ENV, '') <> 'STAGING' THEN
    SIGNAL SQLSTATE '45000'
      SET MESSAGE_TEXT = 'Review 1.1 demo refused: set @IPOMS_DEMO_ENV = STAGING in this session first.';
  END IF;
  IF NOT EXISTS (SELECT 1 FROM production_step WHERE id = 16 AND name = 'QC2' AND stage_id = 4 AND seq = 2)
     OR NOT EXISTS (SELECT 1 FROM production_step WHERE id = 17 AND name = 'Packing' AND stage_id = 5 AND seq = 2) THEN
    SIGNAL SQLSTATE '45000'
      SET MESSAGE_TEXT = 'Review 1.1 demo requires docker/init-db/01..12 (QC2 after the last coating stage).';
  END IF;
  IF EXISTS (SELECT 1 FROM rx_order WHERE order_code = 'DEMO-R11-2611-001') THEN
    SIGNAL SQLSTATE '45000'
      SET MESSAGE_TEXT = 'Review 1.1 demo data is already loaded.';
  END IF;

  START TRANSACTION;

  -- Anonymise baseline people and contact fields. Usernames remain stable for role-based sign-in.
  SET v_phase = 'anonymising baseline contacts';
  UPDATE user_account SET email = CONCAT(username, '@demo.example.invalid') WHERE id BETWEEN 1 AND 10;
  UPDATE employee
  SET full_name = CONCAT('Demo ', UPPER(employee_code))
  WHERE id BETWEEN 1 AND 8;
  UPDATE dealer SET
      name = 'Dai ly Demo Alpha', tax_code = '0000000001', address = 'Dia chi demo, Viet Nam',
      phone = '0000000011', email = 'dealer@demo.example.invalid', contact_person = 'Lien he Demo'
  WHERE id = 1;
  UPDATE branch SET
      name = 'Chi nhanh Demo 01', address = 'Dia chi chi nhanh demo, Viet Nam',
      receiver_name = 'Nguoi nhan Demo', phone = '0000000012', email = 'branch@demo.example.invalid'
  WHERE id = 1;

  -- Order snapshots across the main flow. Product 1 = Coat One; product 2 = AR Crystal.
  SET v_phase = 'creating main-flow orders and JOBs';
  CALL demo_review_11_create_order('DEMO-R11-2611-001', 'PENDING', 2, '2026-11-20 08:00:00', NULL,
      'Moi dat - cho CS tiep nhan (AR)', 0, v_order, v_item, v_right, v_left);
  CALL demo_review_11_create_order('DEMO-R11-2611-002', 'RECEIVED', 1, '2026-11-20 08:30:00', NULL,
      'CS da tiep nhan - cho Lab Leader duyet (Coat One)', 0, v_order, v_item, v_right, v_left);
  CALL demo_review_11_create_order('DEMO-R11-2611-003', 'READY_FOR_PRODUCTION', 2, '2026-11-20 09:00:00', NULL,
      'Lab Leader da duyet - san sang san xuat (AR)', 1, v_order, v_item, v_right, v_left);

  CALL demo_review_11_create_order('DEMO-R11-2611-004', 'IN_PROCESS', 2, '2026-11-20 09:30:00', NULL,
      'Da xong Surface - cho QC1 (AR)', 0, v_order, v_item, v_right, v_left);
  CALL demo_review_11_add_job(v_order, v_item, v_right, v_left, 'JOB-R11-004', 1, 'WAITING_QC1', NULL, v_job);

  CALL demo_review_11_create_order('DEMO-R11-2611-005', 'IN_PROCESS', 1, '2026-11-20 10:00:00', NULL,
      'Coat One da xong Hard Coat - cho QC2', 0, v_order, v_item, v_right, v_left);
  CALL demo_review_11_add_job(v_order, v_item, v_right, v_left, 'JOB-R11-005', 0, 'WAITING_QC2', NULL, v_job);

  CALL demo_review_11_create_order('DEMO-R11-2611-006', 'IN_PROCESS', 2, '2026-11-20 10:30:00', NULL,
      'AR da xong cong doan 4 - cho QC2', 0, v_order, v_item, v_right, v_left);
  CALL demo_review_11_add_job(v_order, v_item, v_right, v_left, 'JOB-R11-006', 1, 'WAITING_QC2', NULL, v_job);

  CALL demo_review_11_create_order('DEMO-R11-2611-007', 'IN_PROCESS', 2, '2026-11-20 11:00:00', NULL,
      'Da PASS QC2 - dang In va Dong goi', 0, v_order, v_item, v_right, v_left);
  CALL demo_review_11_add_job(v_order, v_item, v_right, v_left, 'JOB-R11-007', 1, 'PRINTING', NULL, v_job);

  CALL demo_review_11_create_order('DEMO-R11-2611-008', 'READY_TO_DELIVERY', 1, '2026-11-20 11:30:00', NULL,
      'Da In va Dong goi - san sang giao (Coat One)', 0, v_order, v_item, v_right, v_left);
  CALL demo_review_11_add_job(v_order, v_item, v_right, v_left, 'JOB-R11-008', 0, 'READY', NULL, v_job);

  CALL demo_review_11_create_order('DEMO-R11-2611-009', 'ON_DELIVERING', 2, '2026-11-20 12:00:00',
      '2026-11-24 09:00:00', 'Dang giao hang', 0, v_order, v_item, v_right, v_left);
  CALL demo_review_11_add_job(v_order, v_item, v_right, v_left, 'JOB-R11-009', 1, 'DELIVERED', NULL, v_job);
  SET v_phase = 'creating delivery snapshots';
  INSERT INTO delivery (shipment_no, delivery_method, shipper_name, waybill_no, status, created_by, shipped_at)
  VALUES ('SH-2611-901', 'THIRD_PARTY', 'Don vi giao Demo', 'DEMO-WB-901', 'ON_DELIVERING', 5, '2026-11-24 09:00:00');
  INSERT INTO delivery_item (delivery_id, order_item_id, pair_qty) VALUES (LAST_INSERT_ID(), v_item, 1);

  CALL demo_review_11_create_order('DEMO-R11-2611-010', 'SUCCESS_DELIVERY', 2, '2026-11-12 08:00:00',
      '2026-11-16 09:00:00', 'Da giao - nguon bao hanh AR', 0,
      v_order_completed_ar, v_item_completed_ar, v_right_completed_ar, v_left_completed_ar);
  CALL demo_review_11_add_job(v_order_completed_ar, v_item_completed_ar, v_right_completed_ar, v_left_completed_ar,
      'JOB-R11-010', 1, 'DELIVERED', NULL, v_job);
  INSERT INTO delivery (shipment_no, delivery_method, shipper_name, waybill_no, status, created_by, shipped_at, delivered_at, confirmed_by)
  VALUES ('SH-2611-902', 'THIRD_PARTY', 'Don vi giao Demo', 'DEMO-WB-902', 'SUCCESS', 5,
      '2026-11-16 09:00:00', '2026-11-16 16:00:00', 5);
  INSERT INTO delivery_item (delivery_id, order_item_id, pair_qty) VALUES (LAST_INSERT_ID(), v_item_completed_ar, 1);

  CALL demo_review_11_create_order('DEMO-R11-2611-011', 'SUCCESS_DELIVERY', 1, '2026-11-10 08:00:00',
      '2026-11-14 09:00:00', 'Da giao - nguon bao hanh Coat One', 0,
      v_order_completed_hc, v_item_completed_hc, v_right_completed_hc, v_left_completed_hc);
  CALL demo_review_11_add_job(v_order_completed_hc, v_item_completed_hc, v_right_completed_hc, v_left_completed_hc,
      'JOB-R11-011', 0, 'DELIVERED', NULL, v_job);

  CALL demo_review_11_create_order('DEMO-R11-2611-012', 'SUCCESS_DELIVERY', 2, '2026-11-08 08:00:00',
      '2026-11-12 09:00:00', 'Da giao - nguon tinh huong bao hanh tu choi', 0,
      v_order_completed_reject, v_item_completed_reject, v_right_completed_reject, v_left_completed_reject);
  CALL demo_review_11_add_job(v_order_completed_reject, v_item_completed_reject, v_right_completed_reject, v_left_completed_reject,
      'JOB-R11-012', 1, 'DELIVERED', NULL, v_job);

  -- Warranty tickets and requests: submitted -> CS accepted -> QC result free/chargeable/rejected.
  SET v_phase = 'creating warranty tickets and requests';
  SET v_phase = 'creating warranty tickets';
  INSERT INTO warranty_ticket (ticket_code, rx_order_id, source, created_at) VALUES
      ('WT-2611-901', v_order_completed_ar, 'AUTO', '2026-11-16 16:00:00'),
      ('WT-2611-902', v_order_completed_hc, 'AUTO', '2026-11-14 16:00:00'),
      ('WT-2611-903', v_order_completed_reject, 'AUTO', '2026-11-12 16:00:00');

  SET v_phase = 'creating submitted warranty request';
  INSERT INTO warranty_request (
      request_code, order_item_id, eye, defect_group_id, description, old_lens_status,
      request_status, requested_by, requested_at
  ) VALUES (
      'WR-2611-901', v_item_completed_ar, 'R', 7, 'Anh chung tu demo: lop AR bat thuong',
      'NOT_SENT', 'SUBMITTED', 4, '2026-11-25 08:00:00'
  );
  INSERT INTO attachment (
      file_url, file_name, mime_type, file_size, warranty_request_id, uploaded_by, uploaded_at
  ) VALUES ('/uploads/demo/review-11-warranty-901.png', 'review-11-warranty-901.png', 'image/png', 128,
      LAST_INSERT_ID(), 4, '2026-11-25 08:01:00');

  SET v_phase = 'creating awaiting-QC warranty request';
  INSERT INTO warranty_request (
      request_code, order_item_id, eye, defect_group_id, description, old_lens_status,
      request_status, processing_status, requested_by, requested_at, received_by, received_at
  ) VALUES (
      'WR-2611-902', v_item_completed_hc, 'R', 6, 'CS da nhan - cho QC kiem tra',
      'WAITING_RETURN', 'ACCEPTED', 'AWAITING_QC', 4, '2026-11-25 08:30:00', 5, '2026-11-25 09:00:00'
  );

  SET v_phase = 'creating free warranty request';
  INSERT INTO warranty_request (
      request_code, order_item_id, eye, defect_group_id, description, old_lens_status,
      request_status, processing_status, warranty_result, qc_conclusion, fault_attribution,
      qc_by, qc_at, requested_by, requested_at, received_by, received_at
  ) VALUES (
      'WR-2611-903', v_item_completed_ar, 'L', 7, 'QC ket luan bao hanh mien phi',
      'RECEIVED_AT_LAB', 'ACCEPTED', 'APPROVED_FREE', 'FREE', 'Loi thuoc pham vi bao hanh', 'FACTORY',
      7, '2026-11-25 10:00:00', 4, '2026-11-25 09:10:00', 5, '2026-11-25 09:30:00'
  );
  SET v_request_free = LAST_INSERT_ID();

  SET v_phase = 'creating chargeable warranty request';
  INSERT INTO warranty_request (
      request_code, order_item_id, eye, defect_group_id, description, old_lens_status,
      request_status, processing_status, warranty_result, qc_conclusion, fault_attribution,
      qc_by, qc_at, price_type, price_per_eye, dealer_agreed_at, requested_by, requested_at,
      received_by, received_at, released_by, released_at
  ) VALUES (
      'WR-2611-904', v_item_completed_hc, 'L', 6, 'QC ket luan bao hanh co phi; da tao don -BH',
      'RECEIVED_AT_LAB', 'ACCEPTED', 'IN_PRODUCTION', 'CHARGEABLE', 'Ngoai pham vi bao hanh', 'CUSTOMER',
      7, '2026-11-25 11:00:00', 'STANDARD', 450000, '2026-11-25 12:00:00', 4, '2026-11-25 09:20:00',
      5, '2026-11-25 09:40:00', 6, '2026-11-25 13:00:00'
  );
  SET v_request_chargeable = LAST_INSERT_ID();

  SET v_phase = 'creating rejected warranty request';
  INSERT INTO warranty_request (
      request_code, order_item_id, eye, defect_group_id, description, old_lens_status,
      request_status, processing_status, warranty_result, qc_conclusion, fault_attribution,
      qc_by, qc_at, requested_by, requested_at, received_by, received_at, closed_at, close_reason
  ) VALUES (
      'WR-2611-905', v_item_completed_reject, 'R', 8, 'QC tu choi bao hanh',
      'RECEIVED_AT_LAB', 'ACCEPTED', 'REJECTED', 'REJECTED', 'Khong phat hien loi san pham', 'CUSTOMER',
      7, '2026-11-25 12:00:00', 4, '2026-11-25 09:30:00', 5, '2026-11-25 10:00:00',
      '2026-11-25 12:00:00', 'QC rejected after inspection'
  );

  -- Chargeable warranty remake (-BH), already released and waiting at QC1.
  SET v_phase = 'creating chargeable -BH order';
  CALL demo_review_11_create_order('DEMO-R11-2611-011-BH', 'IN_PROCESS', 1, '2026-11-25 13:00:00', NULL,
      'Don bao hanh co phi -BH dang san xuat', 1, v_bh_order, v_bh_item, v_bh_right, v_bh_left);
  UPDATE rx_order SET warranty_request_id = v_request_chargeable WHERE id = v_bh_order;
  CALL demo_review_11_add_job(v_bh_order, v_bh_item, v_bh_right, v_bh_left, 'JOB-R11-BH11', 0,
      'WAITING_QC1', v_request_chargeable, v_job);

  -- Keep code generators ahead of the seeded review codes.
  SET v_phase = 'updating code sequences';
  INSERT INTO code_sequence (code_type, period, last_seq)
  VALUES ('ORDER', '2611', 912), ('WT', '2611', 903), ('WR', '2611', 905),
         ('SH', '2611', 902)
  ON DUPLICATE KEY UPDATE last_seq = GREATEST(last_seq, VALUES(last_seq));

  COMMIT;
END$$

CALL load_review_11_staging_demo()$$
DROP PROCEDURE load_review_11_staging_demo$$
DROP PROCEDURE demo_review_11_add_job$$
DROP PROCEDURE demo_review_11_create_order$$
DELIMITER ;

-- Review-friendly verification output (no password or secret is selected).
SELECT os.code AS order_status, COUNT(*) AS orders
FROM rx_order o JOIN order_status os ON os.id = o.order_status_id
WHERE o.order_code LIKE 'DEMO-R11-%'
GROUP BY os.code ORDER BY os.id;

SELECT lp.name_daisy AS product, COUNT(*) AS orders
FROM rx_order o JOIN order_item oi ON oi.rx_order_id = o.id
JOIN lens_product lp ON lp.id = oi.lens_product_id
WHERE o.order_code LIKE 'DEMO-R11-%'
GROUP BY lp.id, lp.name_daisy ORDER BY lp.id;

SELECT request_status, processing_status, warranty_result, COUNT(*) AS requests
FROM warranty_request WHERE request_code LIKE 'WR-2611-9%'
GROUP BY request_status, processing_status, warranty_result
ORDER BY request_status, processing_status;

SELECT o.order_code, pj.job_no, ps.stage_no, ps.name AS stage_name, se.status,
       GROUP_CONCAT(DISTINCT jl.lens_status ORDER BY jl.lens_status) AS lens_statuses
FROM rx_order o JOIN order_item oi ON oi.rx_order_id = o.id
JOIN production_job pj ON pj.order_item_id = oi.id
JOIN stage_execution se ON se.production_job_id = pj.id
JOIN production_stage ps ON ps.id = se.stage_id
JOIN job_lens jl ON jl.production_job_id = pj.id
WHERE o.order_code LIKE 'DEMO-R11-%'
GROUP BY o.order_code, pj.job_no, ps.stage_no, ps.name, se.status
ORDER BY o.order_code, ps.stage_no;
