const { validationResult } = require('express-validator');
const db = require('../utils/database');
const logger = require('../utils/logger');

class GeofenceController {
  async validateLocation(req, res, next) {
    try {
      const errors = validationResult(req);
      if (!errors.isEmpty()) {
        return res.status(400).json({
          error: {
            code: 'VALIDATION_ERROR',
            message: 'Invalid input parameters',
            details: errors.array()
          }
        });
      }

      const { latitude, longitude, employeeId, accuracy = 10 } = req.body;

      // Get employee assignments
      const assignmentQuery = `
        SELECT 
          a.project_id,
          a.office_id,
          p.name as project_name,
          p.geofence as project_geofence,
          o.name as office_name,
          o.geofence as office_geofence,
          o.radius_meters as office_radius
        FROM assignments a
        LEFT JOIN projects p ON a.project_id = p.id AND p.status = 'active'
        LEFT JOIN offices o ON a.office_id = o.id AND o.status = 'active'
        WHERE a.employee_id = $1 
        AND (a.end_date IS NULL OR a.end_date >= CURRENT_DATE)
      `;

      const assignments = await db.query(assignmentQuery, [employeeId]);

      if (assignments.rows.length === 0) {
        return res.status(400).json({
          error: {
            code: 'NO_ASSIGNMENTS',
            message: 'Employee has no active assignments',
            timestamp: new Date().toISOString()
          }
        });
      }

      const userPoint = `POINT(${longitude} ${latitude})`;
      const validLocations = [];

      for (const assignment of assignments.rows) {
        let isValid = false;
        let distance = null;

        if (assignment.project_id && assignment.project_geofence) {
          // Check if point is within project polygon
          const projectQuery = `
            SELECT ST_Contains($1::geometry, ST_GeomFromText($2, 4326)) as is_within,
                   ST_Distance($1::geometry::geography, ST_GeomFromText($2, 4326)::geography) as distance
          `;
          const projectResult = await db.query(projectQuery, [assignment.project_geofence, userPoint]);
          
          if (projectResult.rows[0].is_within) {
            isValid = true;
            distance = 0;
          } else {
            distance = Math.round(projectResult.rows[0].distance);
          }

          validLocations.push({
            type: 'project',
            id: assignment.project_id,
            name: assignment.project_name,
            isValid,
            distance,
            accuracy
          });
        }

        if (assignment.office_id && assignment.office_geofence) {
          // Check if point is within office radius
          const officeQuery = `
            SELECT ST_DWithin($1::geometry::geography, ST_GeomFromText($2, 4326)::geography, $3) as is_within,
                   ST_Distance($1::geometry::geography, ST_GeomFromText($2, 4326)::geography) as distance
          `;
          const officeResult = await db.query(officeQuery, [
            assignment.office_geofence, 
            userPoint, 
            assignment.office_radius
          ]);

          if (officeResult.rows[0].is_within) {
            isValid = true;
            distance = Math.round(officeResult.rows[0].distance);
          } else {
            distance = Math.round(officeResult.rows[0].distance);
          }

          validLocations.push({
            type: 'office',
            id: assignment.office_id,
            name: assignment.office_name,
            isValid,
            distance,
            radius: assignment.office_radius,
            accuracy
          });
        }
      }

      const hasValidLocation = validLocations.some(loc => loc.isValid);

      res.json({
        success: true,
        data: {
          isValid: hasValidLocation,
          location: {
            latitude,
            longitude,
            accuracy
          },
          validLocations,
          timestamp: new Date().toISOString()
        }
      });

    } catch (error) {
      next(error);
    }
  }

  async getGeofences(req, res, next) {
    try {
      const { employeeId } = req.query;

      let query = `
        SELECT 
          'project' as type,
          p.id,
          p.project_code as code,
          p.name,
          p.description,
          ST_AsGeoJSON(p.geofence) as geofence,
          p.status,
          p.created_at
        FROM projects p
        WHERE p.status = 'active'
      `;

      const params = [];

      if (employeeId) {
        query += ` AND EXISTS (
          SELECT 1 FROM assignments a 
          WHERE a.project_id = p.id 
          AND a.employee_id = $1 
          AND (a.end_date IS NULL OR a.end_date >= CURRENT_DATE)
        )`;
        params.push(employeeId);
      }

      query += `
        UNION ALL
        SELECT 
          'office' as type,
          o.id,
          NULL as code,
          o.name,
          o.address as description,
          json_build_object(
            'type', 'Feature',
            'geometry', json_build_object(
              'type', 'Point',
              'coordinates', array[ST_X(o.geofence), ST_Y(o.geofence)]
            ),
            'properties', json_build_object(
              'radius', o.radius_meters
            )
          )::text as geofence,
          o.status,
          o.created_at
        FROM offices o
        WHERE o.status = 'active'
      `;

      if (employeeId) {
        query += ` AND EXISTS (
          SELECT 1 FROM assignments a 
          WHERE a.office_id = o.id 
          AND a.employee_id = $${params.length + 1}
          AND (a.end_date IS NULL OR a.end_date >= CURRENT_DATE)
        )`;
        params.push(employeeId);
      }

      query += ` ORDER BY created_at DESC`;

      const result = await db.query(query, params);

      const geofences = result.rows.map(row => ({
        ...row,
        geofence: JSON.parse(row.geofence)
      }));

      res.json({
        success: true,
        data: geofences
      });

    } catch (error) {
      next(error);
    }
  }

  async createGeofence(req, res, next) {
    try {
      const errors = validationResult(req);
      if (!errors.isEmpty()) {
        return res.status(400).json({
          error: {
            code: 'VALIDATION_ERROR',
            message: 'Invalid input parameters',
            details: errors.array()
          }
        });
      }

      const { type, name, description, geofence, code, address, radius } = req.body;

      if (type === 'project') {
        // Create project with polygon geofence
        const query = `
          INSERT INTO projects (project_code, name, description, geofence)
          VALUES ($1, $2, $3, ST_GeomFromGeoJSON($4))
          RETURNING id, project_code, name, description, ST_AsGeoJSON(geofence) as geofence, created_at
        `;
        
        const result = await db.query(query, [code, name, description, JSON.stringify(geofence)]);
        
        res.status(201).json({
          success: true,
          data: {
            ...result.rows[0],
            type: 'project',
            geofence: JSON.parse(result.rows[0].geofence)
          }
        });

      } else if (type === 'office') {
        // Create office with point + radius geofence
        const query = `
          INSERT INTO offices (name, address, geofence, radius_meters)
          VALUES ($1, $2, ST_GeomFromGeoJSON($3), $4)
          RETURNING id, name, address, 
                    json_build_object(
                      'type', 'Feature',
                      'geometry', json_build_object(
                        'type', 'Point',
                        'coordinates', array[ST_X(geofence), ST_Y(geofence)]
                      ),
                      'properties', json_build_object(
                        'radius', radius_meters
                      )
                    ) as geofence,
                    created_at
        `;
        
        const result = await db.query(query, [name, address, JSON.stringify(geofence.geometry), radius]);
        
        res.status(201).json({
          success: true,
          data: {
            ...result.rows[0],
            type: 'office',
            geofence: result.rows[0].geofence
          }
        });
      }

    } catch (error) {
      next(error);
    }
  }

  async updateGeofence(req, res, next) {
    try {
      const { id } = req.params;
      const { type, name, description, geofence, code, address, radius } = req.body;

      if (type === 'project') {
        const query = `
          UPDATE projects 
          SET name = $1, description = $2, geofence = ST_GeomFromGeoJSON($3), project_code = $4, updated_at = NOW()
          WHERE id = $5
          RETURNING id, project_code, name, description, ST_AsGeoJSON(geofence) as geofence, updated_at
        `;
        
        const result = await db.query(query, [name, description, JSON.stringify(geofence), code, id]);
        
        if (result.rows.length === 0) {
          return res.status(404).json({
            error: {
              code: 'GEOFENCE_NOT_FOUND',
              message: 'Geofence not found'
            }
          });
        }

        res.json({
          success: true,
          data: {
            ...result.rows[0],
            type: 'project',
            geofence: JSON.parse(result.rows[0].geofence)
          }
        });

      } else if (type === 'office') {
        const query = `
          UPDATE offices 
          SET name = $1, address = $2, geofence = ST_GeomFromGeoJSON($3), radius_meters = $4, updated_at = NOW()
          WHERE id = $5
          RETURNING id, name, address, 
                    json_build_object(
                      'type', 'Feature',
                      'geometry', json_build_object(
                        'type', 'Point',
                        'coordinates', array[ST_X(geofence), ST_Y(geofence)]
                      ),
                      'properties', json_build_object(
                        'radius', radius_meters
                      )
                    ) as geofence,
                    updated_at
        `;
        
        const result = await db.query(query, [name, address, JSON.stringify(geofence.geometry), radius, id]);
        
        if (result.rows.length === 0) {
          return res.status(404).json({
            error: {
              code: 'GEOFENCE_NOT_FOUND',
              message: 'Geofence not found'
            }
          });
        }

        res.json({
          success: true,
          data: {
            ...result.rows[0],
            type: 'office',
            geofence: result.rows[0].geofence
          }
        });
      }

    } catch (error) {
      next(error);
    }
  }

  async deleteGeofence(req, res, next) {
    try {
      const { id } = req.params;
      const { type } = req.query;

      let query;
      if (type === 'project') {
        query = 'UPDATE projects SET status = $1 WHERE id = $2 RETURNING id';
      } else if (type === 'office') {
        query = 'UPDATE offices SET status = $1 WHERE id = $2 RETURNING id';
      } else {
        return res.status(400).json({
          error: {
            code: 'INVALID_TYPE',
            message: 'Type must be either "project" or "office"'
          }
        });
      }

      const result = await db.query(query, ['inactive', id]);

      if (result.rows.length === 0) {
        return res.status(404).json({
          error: {
            code: 'GEOFENCE_NOT_FOUND',
            message: 'Geofence not found'
          }
        });
      }

      res.json({
        success: true,
        message: 'Geofence deleted successfully'
      });

    } catch (error) {
      next(error);
    }
  }
}

module.exports = new GeofenceController();