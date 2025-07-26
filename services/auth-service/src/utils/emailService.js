const nodemailer = require('nodemailer');
const logger = require('./logger');

class EmailService {
  constructor() {
    this.transporter = nodemailer.createTransport({
      host: process.env.SMTP_HOST || 'smtp.gmail.com',
      port: process.env.SMTP_PORT || 587,
      secure: false,
      auth: {
        user: process.env.SMTP_USER,
        pass: process.env.SMTP_PASS
      }
    });
  }

  async sendRegistrationNotification(data) {
    // In development mode, just log the email instead of sending
    if (process.env.NODE_ENV === 'development') {
      logger.info('Registration notification (DEV MODE):', {
        to: 'ta@gulfmarvel.com',
        subject: `New User Registration Request - ${data.firstName} ${data.lastName}`,
        data
      });
      return;
    }

    const { requestId, firstName, lastName, email, phone, attachmentType, attachmentName, registrationToken } = data;
    
    const authorizeUrl = `${process.env.FRONTEND_URL}/admin/authorize?token=${registrationToken}&action=authorize`;
    const rejectUrl = `${process.env.FRONTEND_URL}/admin/authorize?token=${registrationToken}&action=reject`;

    const htmlContent = `
      <!DOCTYPE html>
      <html>
      <head>
        <style>
          body { font-family: Arial, sans-serif; line-height: 1.6; color: #333; }
          .container { max-width: 600px; margin: 0 auto; padding: 20px; }
          .header { background-color: #1976d2; color: white; padding: 20px; text-align: center; }
          .content { padding: 20px; background-color: #f9f9f9; }
          .user-details { background-color: white; padding: 15px; margin: 15px 0; border-left: 4px solid #1976d2; }
          .actions { text-align: center; margin: 30px 0; }
          .btn { display: inline-block; padding: 12px 24px; margin: 0 10px; text-decoration: none; border-radius: 5px; font-weight: bold; }
          .btn-approve { background-color: #4caf50; color: white; }
          .btn-reject { background-color: #f44336; color: white; }
          .footer { text-align: center; padding: 20px; color: #666; font-size: 12px; }
        </style>
      </head>
      <body>
        <div class="container">
          <div class="header">
            <h1>New User Registration Request</h1>
          </div>
          <div class="content">
            <p>A new user has submitted a registration request for the Geo-Attendance System.</p>
            
            <div class="user-details">
              <h3>User Details:</h3>
              <p><strong>Name:</strong> ${firstName} ${lastName}</p>
              <p><strong>Email:</strong> ${email}</p>
              <p><strong>Phone:</strong> ${phone}</p>
              <p><strong>Requested Assignment:</strong> ${attachmentType.charAt(0).toUpperCase() + attachmentType.slice(1)} - ${attachmentName}</p>
              <p><strong>Request ID:</strong> ${requestId}</p>
            </div>

            <div class="actions">
              <a href="${authorizeUrl}" class="btn btn-approve">AUTHORIZE USER</a>
              <a href="${rejectUrl}" class="btn btn-reject">REJECT REQUEST</a>
            </div>

            <p><strong>Next Steps:</strong></p>
            <ul>
              <li>Click "AUTHORIZE USER" to approve and assign a role to this user</li>
              <li>Click "REJECT REQUEST" to decline the registration</li>
              <li>The user will be notified of your decision via email</li>
            </ul>
          </div>
          <div class="footer">
            <p>This is an automated message from the Geo-Attendance System</p>
            <p>Please do not reply to this email</p>
          </div>
        </div>
      </body>
      </html>
    `;

    const mailOptions = {
      from: process.env.EMAIL_FROM || 'noreply@geoattendance.com',
      to: 'ta@gulfmarvel.com',
      subject: `New User Registration Request - ${firstName} ${lastName}`,
      html: htmlContent
    };

    try {
      await this.transporter.sendMail(mailOptions);
      logger.info(`Registration notification sent to system administrator for ${email}`);
    } catch (error) {
      logger.error('Failed to send registration notification:', error);
      throw error;
    }
  }

  async sendRegistrationApproval(data) {
    // In development mode, just log the email instead of sending
    if (process.env.NODE_ENV === 'development') {
      logger.info('Registration approval (DEV MODE):', {
        to: data.email,
        subject: `Registration Approved - Welcome to Geo-Attendance System`,
        data
      });
      return;
    }

    const { email, firstName, lastName, role, employeeCode, tempPassword, attachmentType, attachmentName } = data;

    const roleDisplayName = {
      'general_user': 'General User',
      'manager': 'Manager',
      'super_user': 'Super User'
    }[role];

    const enrollmentInstructions = role === 'general_user' 
      ? 'Enrollment must be completed in the presence of your assigned Manager.'
      : 'You can complete your face enrollment independently.';

    const htmlContent = `
      <!DOCTYPE html>
      <html>
      <head>
        <style>
          body { font-family: Arial, sans-serif; line-height: 1.6; color: #333; }
          .container { max-width: 600px; margin: 0 auto; padding: 20px; }
          .header { background-color: #4caf50; color: white; padding: 20px; text-align: center; }
          .content { padding: 20px; background-color: #f9f9f9; }
          .credentials { background-color: white; padding: 15px; margin: 15px 0; border-left: 4px solid #4caf50; }
          .warning { background-color: #fff3cd; padding: 15px; margin: 15px 0; border-left: 4px solid #ffc107; }
          .footer { text-align: center; padding: 20px; color: #666; font-size: 12px; }
        </style>
      </head>
      <body>
        <div class="container">
          <div class="header">
            <h1>Registration Approved!</h1>
          </div>
          <div class="content">
            <p>Dear ${firstName} ${lastName},</p>
            
            <p>Congratulations! Your registration request for the Geo-Attendance System has been approved.</p>
            
            <div class="credentials">
              <h3>Your Account Details:</h3>
              <p><strong>Role:</strong> ${roleDisplayName}</p>
              <p><strong>Employee Code:</strong> ${employeeCode}</p>
              <p><strong>Email:</strong> ${email}</p>
              <p><strong>Temporary Password:</strong> <code>${tempPassword}</code></p>
              <p><strong>Assignment:</strong> ${attachmentType.charAt(0).toUpperCase() + attachmentType.slice(1)} - ${attachmentName}</p>
            </div>

            <div class="warning">
              <h3>Important - Face Enrollment Required:</h3>
              <p>Before you can use the attendance system, you must complete your face enrollment.</p>
              <p><strong>${enrollmentInstructions}</strong></p>
            </div>

            <p><strong>Next Steps:</strong></p>
            <ol>
              <li>Download and install the Geo-Attendance mobile app</li>
              <li>Log in using your email and temporary password</li>
              <li>You will be prompted to change your password on first login</li>
              <li>Complete your face enrollment as instructed</li>
              <li>Start using the system for attendance tracking</li>
            </ol>

            <p>If you have any questions or need assistance, please contact your supervisor or the system administrator.</p>
          </div>
          <div class="footer">
            <p>Welcome to the Geo-Attendance System!</p>
            <p>This is an automated message - please do not reply</p>
          </div>
        </div>
      </body>
      </html>
    `;

    const mailOptions = {
      from: process.env.EMAIL_FROM || 'noreply@geoattendance.com',
      to: email,
      subject: `Registration Approved - Welcome to Geo-Attendance System`,
      html: htmlContent
    };

    try {
      await this.transporter.sendMail(mailOptions);
      logger.info(`Registration approval sent to ${email}`);
    } catch (error) {
      logger.error('Failed to send registration approval:', error);
      throw error;
    }
  }

  async sendRegistrationRejection(data) {
    // In development mode, just log the email instead of sending
    if (process.env.NODE_ENV === 'development') {
      logger.info('Registration rejection (DEV MODE):', {
        to: data.email,
        subject: `Registration Request Declined - Geo-Attendance System`,
        data
      });
      return;
    }

    const { email, firstName, lastName, reason } = data;

    const htmlContent = `
      <!DOCTYPE html>
      <html>
      <head>
        <style>
          body { font-family: Arial, sans-serif; line-height: 1.6; color: #333; }
          .container { max-width: 600px; margin: 0 auto; padding: 20px; }
          .header { background-color: #f44336; color: white; padding: 20px; text-align: center; }
          .content { padding: 20px; background-color: #f9f9f9; }
          .reason { background-color: white; padding: 15px; margin: 15px 0; border-left: 4px solid #f44336; }
          .footer { text-align: center; padding: 20px; color: #666; font-size: 12px; }
        </style>
      </head>
      <body>
        <div class="container">
          <div class="header">
            <h1>Registration Request Declined</h1>
          </div>
          <div class="content">
            <p>Dear ${firstName} ${lastName},</p>
            
            <p>We regret to inform you that your registration request for the Geo-Attendance System has been declined.</p>
            
            ${reason ? `
            <div class="reason">
              <h3>Reason:</h3>
              <p>${reason}</p>
            </div>
            ` : ''}

            <p>If you believe this decision was made in error or if you have additional information to provide, please contact the system administrator at ta@gulfmarvel.com.</p>
            
            <p>Thank you for your interest in the Geo-Attendance System.</p>
          </div>
          <div class="footer">
            <p>This is an automated message from the Geo-Attendance System</p>
            <p>Please do not reply to this email</p>
          </div>
        </div>
      </body>
      </html>
    `;

    const mailOptions = {
      from: process.env.EMAIL_FROM || 'noreply@geoattendance.com',
      to: email,
      subject: `Registration Request Declined - Geo-Attendance System`,
      html: htmlContent
    };

    try {
      await this.transporter.sendMail(mailOptions);
      logger.info(`Registration rejection sent to ${email}`);
    } catch (error) {
      logger.error('Failed to send registration rejection:', error);
      throw error;
    }
  }
}

module.exports = new EmailService();