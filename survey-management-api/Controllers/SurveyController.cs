using Microsoft.AspNetCore.Mvc;
using Microsoft.EntityFrameworkCore;
using SurveyAPI.Data;
using SurveyAPI.DTOs;
using SurveyAPI.Models;

namespace SurveyAPI.Controllers
{
    [ApiController]
    [Route("api/[controller]")]
    public class SurveyController : ControllerBase
    {
        private readonly AppDbContext _context;

        public SurveyController(AppDbContext context)
        {
            _context = context;
        }

        [HttpPost]
        public async Task<IActionResult> Create([FromBody] SurveyCreateDto dto)
        {
            var researcherExists = await _context.Researchers.AnyAsync(r => r.Id == dto.ResearcherId);
            if (!researcherExists)
            {
                return BadRequest(new { message = "Researcher does not exist." });
            }

            var survey = new Survey
            {
                Title = dto.Title,
                Description = dto.Description,
                ResearcherId = dto.ResearcherId,
                CreatedAt = DateTime.Now
            };

            _context.Surveys.Add(survey);
            await _context.SaveChangesAsync();

            return Ok(survey);
        }

        [HttpGet]
        public async Task<IActionResult> GetAll()
        {
            var surveys = await _context.Surveys
                .Select(s => new
                {
                    s.Id,
                    s.Title,
                    s.Description,
                    s.ResearcherId,
                    s.CreatedAt
                })
                .ToListAsync();

            return Ok(surveys);
        }

        [HttpGet("{id}")]
        public async Task<IActionResult> GetById(int id)
        {
            var survey = await _context.Surveys
                .Select(s => new
                {
                    s.Id,
                    s.Title,
                    s.Description,
                    s.ResearcherId,
                    s.CreatedAt
                })
                .FirstOrDefaultAsync(s => s.Id == id);

            if (survey == null)
            {
                return NotFound(new { message = "Survey not found." });
            }

            return Ok(survey);
        }

        [HttpGet("researcher/{researcherId}")]
        public async Task<IActionResult> GetByResearcher(int researcherId)
        {
            var surveys = await _context.Surveys
                .Where(s => s.ResearcherId == researcherId)
                .Select(s => new
                {
                    s.Id,
                    s.Title,
                    s.Description,
                    s.ResearcherId,
                    s.CreatedAt
                })
                .ToListAsync();

            return Ok(surveys);
        }

        [HttpGet("full/{surveyId}")]
        public async Task<IActionResult> GetFullSurvey(int surveyId)
        {
            var survey = await _context.Surveys
                .Include(s => s.Questions)
                    .ThenInclude(q => q.QuestionOptions)
                .FirstOrDefaultAsync(s => s.Id == surveyId);

            if (survey == null)
            {
                return NotFound(new { message = "Survey not found." });
            }

            var result = new SurveyFullDto
            {
                Id = survey.Id,
                Title = survey.Title,
                Description = survey.Description,
                ResearcherId = survey.ResearcherId,
                CreatedAt = survey.CreatedAt,
                Questions = survey.Questions
                    .OrderBy(q => q.OrderNumber)
                    .Select(q => new QuestionDetailsDto
                    {
                        Id = q.Id,
                        QuestionText = q.QuestionText,
                        QuestionType = q.QuestionType,
                        IsRequired = q.IsRequired,
                        OrderNumber = q.OrderNumber,
                        QuestionOptions = q.QuestionOptions
                            .Select(o => new QuestionOptionDetailsDto
                            {
                                Id = o.Id,
                                OptionText = o.OptionText
                            }).ToList()
                    }).ToList()
            };

            return Ok(result);
        }

        [HttpPut("{id}")]
        public async Task<IActionResult> Update(int id, [FromBody] SurveyUpdateDto dto)
        {
            var survey = await _context.Surveys.FindAsync(id);
            if (survey == null)
            {
                return NotFound(new { message = "Survey not found." });
            }

            survey.Title = dto.Title;
            survey.Description = dto.Description;

            await _context.SaveChangesAsync();

            return Ok(survey);
        }

        [HttpDelete("{id}")]
        public async Task<IActionResult> Delete(int id)
        {
            var survey = await _context.Surveys.FindAsync(id);
            if (survey == null)
            {
                return NotFound(new { message = "Survey not found." });
            }

            _context.Surveys.Remove(survey);
            await _context.SaveChangesAsync();

            return Ok(new { message = "Survey deleted successfully." });
        }
    }
}