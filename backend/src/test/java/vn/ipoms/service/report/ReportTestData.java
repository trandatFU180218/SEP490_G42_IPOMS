package vn.ipoms.service.report;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;

/** Inserts small sets of report source data. Ids are chosen here, so the same calls always give the same rows. */
class ReportTestData {

    static final long USER = 1;
    static final long QC = 20;
    static final long WORKER_1 = 11, WORKER_2 = 12;
    /** Lens products: SV Standard 1.56, SV Smart Thin 1.60, BF Standard 1.56, SV Standard 1.56 photochromic,
     *  PAL (FF PRO) Standard 1.56, SV Standard 1.56 polarised. */
    static final long SV = 1, SMART_THIN = 2, BF = 3, PHOTOCHROMIC = 4, FF_PRO = 5, POLARISED = 6;
    /** Blanks: SV without ADD, FT with ADD 2.00. */
    static final long BLANK_SV = 1, BLANK_FT = 2;
    static final long TINT = 1, MIRROR = 2, BLUE_RELAX = 3, OVER_SPEC = 4;

    private final JdbcTemplate jdbc;
    private final Map<String, Long> lenses = new HashMap<>();
    private long nextId = 1000;

    ReportTestData(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** A pair ordered on one order line. */
    record Pair(long order, long item, long right, long left) { }

    static LocalDateTime at(String value) {
        return LocalDateTime.parse(value.length() == 10 ? value + "T08:00" : value);
    }

    void insertCatalog() {
        jdbc.update("INSERT INTO user_account (id,username,password_hash) VALUES (1,'director','x'),(2,'qc','x'),(3,'dealer','x')");
        jdbc.update("INSERT INTO user_role (user_id,role_id) SELECT 2,id FROM role WHERE code='QC'");
        jdbc.update("""
                INSERT INTO employee (id,employee_code,full_name,department,user_id) VALUES
                  (11,'W01','Worker One','PRODUCTION',NULL),(12,'W02','Worker Two','PRODUCTION',NULL),(20,'QC01','Inspector','QC',2)""");
        jdbc.update("""
                INSERT INTO dealer (id,dealer_code,name,address,phone,email,contact_person,head_office_user_id,created_by)
                VALUES (1,'D001','Dealer','Address','0900000001','d@example.com','Contact',3,1)""");
        jdbc.update("INSERT INTO brand (id,name) VALUES (1,'Brand A')");
        jdbc.update("INSERT INTO lens_material (id,name) VALUES (1,'MR-8')");
        jdbc.update("INSERT INTO vision_zone (id,name) VALUES (1,'Zone')");
        jdbc.update("INSERT INTO refractive_index (id,name,index_value) VALUES (1,'1.56',1.56),(2,'1.60',1.60)");
        jdbc.update("INSERT INTO lens_type (id,code,name) VALUES (1,'SV','Single vision'),(2,'BF','Bifocal'),(3,'PAL','Progressive')");
        jdbc.update("INSERT INTO lens_design (id,name) VALUES (1,'Standard'),(2,'Smart Thin')");
        jdbc.update("INSERT INTO coating (id,name) VALUES (1,'Crystal')");
        jdbc.update("INSERT INTO color_feature (id,name,is_photochromic) VALUES (1,'Light Adapt',1),(2,'Polar X',0)");
        jdbc.update("""
                INSERT INTO lens_product (id,daisy_code,name_daisy,brand_id,lens_type_id,lens_design_id,vision_zone_id,
                    refractive_index_id,lens_material_id,coating_id,color_feature_id) VALUES
                  (1,'P1','SV 1.56',1,1,1,1,1,1,1,NULL),(2,'P2','SV Smart Thin 1.60',1,1,2,1,2,1,1,NULL),
                  (3,'P3','BF 1.56',1,2,1,1,1,1,1,NULL),(4,'P4','SV 1.56 photochromic',1,1,1,1,1,1,1,1),
                  (5,'P5','FF PRO 1.56',1,3,1,1,1,1,1,NULL),(6,'P6','SV 1.56 polarised',1,1,1,1,1,1,1,2)""");
        jdbc.update("""
                INSERT INTO technical_limit (id,lens_type_id,refractive_index_id,lens_design_id,sph_min,sph_max,cyl_min,cyl_max,mcomp)
                VALUES (1,1,2,2,-8,4,-4,0,6)""");
        jdbc.update("INSERT INTO service_group (id,name) VALUES (1,'Services')");
        jdbc.update("""
                INSERT INTO additional_service (id,service_code,name,service_group_id,retail_price,is_mandatory_over_limit,
                    is_mirror_coating,tint_type) VALUES
                  (1,'100001','Tint',1,300000,0,0,'SOLID'),(2,'100023','Mirror',1,1500000,0,1,NULL),
                  (3,'990105','Blue Relax on photochromic',1,500000,0,0,NULL),(4,'990106','Over-spec',1,275000,1,0,NULL)""");
        jdbc.update("INSERT INTO service_rule (id,additional_service_id,photochromic_required) VALUES (1,1,0),(2,3,1)");
        jdbc.update("INSERT INTO catalog_import (id,import_type,version_no,file_name,is_current,imported_by) VALUES (1,'BLANK',1,'b.xlsx',1,1)");
        jdbc.update("""
                INSERT INTO blank (id,catalog_import_id,blank_code,brand_id,refractive_index_id,lens_material_id,blank_type,base,dia,add_power)
                VALUES (1,1,'B-SV',1,1,1,'SV',4.00,70,NULL),(2,1,'B-FT',1,1,1,'FT',6.00,65,2.00)""");
    }

    /** An order line of one pair, SPH -1.00 / CYL 0 on both eyes, 1,000,000 VND. */
    Pair pair(String code, long product, String status, String submittedAt) {
        long order = nextId++, item = nextId++, right = nextId++, left = nextId++;
        jdbc.update("""
                INSERT INTO rx_order (id,order_code,dealer_id,created_by,order_source,order_status_id,retail_total,total_amount,submitted_at)
                SELECT ?,?,1,3,'DEALER',id,1000000,1000000,? FROM order_status WHERE code=?""", order, code, at(submittedAt), status);
        jdbc.update("INSERT INTO order_item (id,rx_order_id,line_no,lens_product_id,pair_type,quantity,unit_price,line_total)"
                + " VALUES (?,?,1,?,'PAIR',1,1000000,1000000)", item, order, product);
        jdbc.update("INSERT INTO order_eye (id,order_item_id,side,sph,cyl) VALUES (?,?,'R',-1,0),(?,?,'L',-1,0)", right, item, left, item);
        return new Pair(order, item, right, left);
    }

    /** Another line on the order of {@code pair}; its eyes are not needed by the revenue figures. */
    void line(Pair pair, int lineNo, long product, long lineTotal) {
        jdbc.update("INSERT INTO order_item (id,rx_order_id,line_no,lens_product_id,pair_type,quantity,unit_price,line_total)"
                + " VALUES (?,?,?,?,'PAIR',1,?,?)", nextId++, pair.order(), lineNo, product, lineTotal, lineTotal);
    }

    /** Order total frozen at submission: lines plus services, less the discount, VAT included. */
    void total(Pair pair, long retailTotal, long totalAmount) {
        jdbc.update("UPDATE rx_order SET retail_total=?, discount_amount=?, total_amount=? WHERE id=?", retailTotal,
                retailTotal - totalAmount, totalAmount, pair.order());
    }

    void eye(long eye, String assignments) {
        jdbc.update("UPDATE order_eye SET " + assignments + " WHERE id=?", eye);
    }

    void item(Pair pair, String assignments) {
        jdbc.update("UPDATE order_item SET " + assignments + " WHERE id=?", pair.item());
    }

    void service(Pair pair, long service, long price) {
        jdbc.update("INSERT INTO order_item_service (order_item_id,additional_service_id,unit_price) VALUES (?,?,?)", pair.item(), service, price);
    }

    /** ORIGINAL (first attempt) or REMAKE of {@code parent}, with one lens per side of {@code sides} ("RL", "R", "L"). */
    long job(Pair pair, Long parent, String sides, long blank, String approvedAt) {
        long job = nextId++;
        if (parent != null) jdbc.update("UPDATE production_job SET job_active=0 WHERE id=?", parent);
        jdbc.update("""
                INSERT INTO production_job (id,order_item_id,job_no,attempt_no,attempt_type,parent_job_id,approved_by,approved_at)
                VALUES (?,?,?,?,?,?,1,?)""", job, pair.item(), "J" + job, parent == null ? 1 : 2, parent == null ? "ORIGINAL" : "REMAKE",
                parent, at(approvedAt));
        for (char side : sides.toCharArray()) {
            long lens = nextId++;
            jdbc.update("INSERT INTO job_lens (id,production_job_id,order_eye_id,blank_id) VALUES (?,?,?,?)", lens, job,
                    side == 'R' ? pair.right() : pair.left(), blank);
            lenses.put(job + "" + side, lens);
        }
        return job;
    }

    /** The JOB of a "-BH" order: both lenses made again on new blanks for the claim. */
    long warrantyJob(Pair pair, long claim, String approvedAt) {
        long job = job(pair, null, "RL", BLANK_SV, approvedAt);
        jdbc.update("UPDATE production_job SET attempt_type='WARRANTY_REMAKE', warranty_request_id=? WHERE id=?", claim, job);
        return job;
    }

    long qc(long job, char side, String checkpoint, String result, String inspectedAt) {
        long id = nextId++;
        jdbc.update("INSERT INTO qc_inspection (id,job_lens_id,checkpoint,result,inspected_by,inspected_at) VALUES (?,?,?,?,?,?)",
                id, lenses.get(job + "" + side), checkpoint, result, QC, at(inspectedAt));
        return id;
    }

    /** Both lenses of the job pass QC2, so both are produced. */
    void produced(long job, String inspectedAt) {
        for (char side : new char[] {'R', 'L'}) if (lenses.containsKey(job + "" + side)) qc(job, side, "QC2", "PASS", inspectedAt);
    }

    /** Defect report of a worker; {@code group} is 1-8, the group of the defect code. */
    long defect(long job, String eye, int group, Long worker, long stage, String reportedAt) {
        long id = nextId++;
        jdbc.update("""
                INSERT INTO defect_report (id,production_job_id,eye,source,defect_code_id,responsible_stage_id,responsible_worker_id,
                    reported_by,reported_at)
                SELECT ?,?,?,'WORKER',MIN(id),?,?,11,? FROM defect_code WHERE defect_group_id=?""",
                id, job, eye, stage, worker, at(reportedAt), group);
        return id;
    }

    void decide(long report, String decision, String eye, String decidedAt) {
        jdbc.update("""
                INSERT INTO lab_disposition (id,defect_report_id,decision,eye,return_stage_id,reason,decided_by,decided_at)
                VALUES (?,?,?,?,?,'Reason of at least twenty characters',1,?)""",
                nextId++, report, decision, eye, "REWORK".equals(decision) ? 2 : null, at(decidedAt));
    }

    /** Claim on a delivered pair; {@code fault} FACTORY / CUSTOMER_USE after QC, null while waiting for QC. */
    long warranty(Pair pair, String eye, int group, String result, String fault, String requestedAt) {
        long id = nextId++;
        jdbc.update("""
                INSERT INTO warranty_request (id,request_code,order_item_id,eye,defect_group_id,description,request_status,processing_status,
                    warranty_result,qc_conclusion,fault_attribution,qc_by,qc_at,requested_by,requested_at)
                VALUES (?,?,?,?,?,'Description','ACCEPTED',?,?,?,?,?,?,3,?)""",
                id, "WR-2611-" + id, pair.item(), eye, group,
                result == null ? "AWAITING_QC" : "FREE".equals(result) ? "APPROVED_FREE" : result, result,
                result == null ? null : "Conclusion of the inspection", fault, result == null ? null : QC,
                result == null ? null : at(requestedAt).plusDays(1), at(requestedAt));
        return id;
    }

    void delivered(Pair pair, String deliveredAt) {
        long id = nextId++;
        jdbc.update("INSERT INTO delivery (id,shipment_no,delivery_method,status,created_by,shipped_at,delivered_at) VALUES (?,?,?,'SUCCESS',1,?,?)",
                id, "SH-2611-" + id, "COURIER", at(deliveredAt), at(deliveredAt));
        jdbc.update("INSERT INTO delivery_item (delivery_id,order_item_id) VALUES (?,?)", id, pair.item());
    }

    /** A coating batch (stage 3 or 4) of the jobs, one FINISHED run per job. */
    void batch(String code, long stage, Long worker, int minutes, String completedAt, long... jobs) {
        long batch = nextId++;
        jdbc.update("INSERT INTO coating_batch (id,batch_code,stage_id,worker_id,started_at,completed_at) VALUES (?,?,?,?,?,?)",
                batch, code, stage, worker, at(completedAt).minusMinutes(minutes), at(completedAt));
        for (long job : jobs) {
            long run = run(job, stage, worker, "BOTH", "FINISHED", false, 0, false, minutes, completedAt);
            jdbc.update("UPDATE stage_execution SET coating_batch_id=? WHERE id=?", batch, run);
        }
    }

    /** A stage run of {@code minutes}, standard time 30 minutes per lens. */
    long run(long job, long stage, Long worker, String eye, String status, boolean rework, int ng, boolean fast, int minutes, String completedAt) {
        long id = nextId++;
        jdbc.update("""
                INSERT INTO stage_execution (id,production_job_id,stage_id,seq,eye,status,is_rework,worker_id,started_at,completed_at,ng_qty,
                    is_flagged,std_minutes_applied) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,30)""",
                id, job, stage, stage, eye, status, rework, worker, at(completedAt).minusMinutes(minutes), at(completedAt), ng, fast);
        return id;
    }
}
