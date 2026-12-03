-- Five more companies for company practice: LTIMindtree, IBM, Zoho,
-- Virtusa and Persistent. Each takes the topic mix of the existing test
-- closest to its pattern. One statement each, safe to run again.
update public.questions set company_tags = company_tags || 'LTIMindtree'::text
 where 'Cognizant' = any(company_tags) and not 'LTIMindtree' = any(company_tags);   -- quant, logical, verbal
update public.questions set company_tags = company_tags || 'IBM'::text
 where 'Accenture' = any(company_tags) and not 'IBM' = any(company_tags);           -- cognitive, abstract reasoning
update public.questions set company_tags = company_tags || 'Zoho'::text
 where 'Infosys' = any(company_tags) and not 'Zoho' = any(company_tags);            -- puzzles, reasoning, maths
update public.questions set company_tags = company_tags || 'Virtusa'::text
 where 'Wipro' = any(company_tags) and not 'Virtusa' = any(company_tags);           -- quant, analytical, verbal
update public.questions set company_tags = company_tags || 'Persistent'::text
 where 'TCS NQT' = any(company_tags) and not 'Persistent' = any(company_tags);      -- numerical, reasoning, verbal
